package com.bakerstock.web;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.server.ResponseStatusException;

import com.bakerstock.dominio.AccionAuditoria;
import com.bakerstock.dominio.EventoAuditoria;
import com.bakerstock.dominio.Insumo;
import com.bakerstock.dominio.Producto;
import com.bakerstock.dominio.Receta;
import com.bakerstock.dominio.RecetaInsumo;
import com.bakerstock.dominio.ResultadoAuditoria;
import com.bakerstock.dominio.Usuario;
import com.bakerstock.repositorio.EventoAuditoriaRepository;
import com.bakerstock.repositorio.InsumoRepository;
import com.bakerstock.repositorio.ProduccionRepository;
import com.bakerstock.repositorio.RecetaRepository;
import com.bakerstock.repositorio.UsuarioRepository;

import org.springframework.context.MessageSource;
import org.springframework.context.i18n.LocaleContextHolder;

import jakarta.validation.Valid;

@Controller
public class RecetaController {

	private final RecetaRepository recetaRepository;
	private final ProduccionRepository produccionRepository;
	private final InsumoRepository insumoRepository;
	private final UsuarioRepository usuarioRepository;
	private final EventoAuditoriaRepository eventoAuditoriaRepository;
	private final MessageSource mensajes;

	public RecetaController(RecetaRepository recetaRepository, ProduccionRepository produccionRepository,
			InsumoRepository insumoRepository, UsuarioRepository usuarioRepository,
			EventoAuditoriaRepository eventoAuditoriaRepository, MessageSource mensajes) {
		this.recetaRepository = recetaRepository;
		this.produccionRepository = produccionRepository;
		this.insumoRepository = insumoRepository;
		this.usuarioRepository = usuarioRepository;
		this.eventoAuditoriaRepository = eventoAuditoriaRepository;
		this.mensajes = mensajes;
	}

	@GetMapping("/recetas")
	public String lista(Model model) {
		model.addAttribute("recetas", recetaRepository.findAllByOrderByNombreAsc());
		return "recetas/lista";
	}

	@GetMapping("/recetas/nueva")
	public String nuevo(Model model) {
		if (!model.containsAttribute("formulario")) {
			model.addAttribute("formulario", new RecetaForm());
		}
		model.addAttribute("insumos", insumoRepository.buscar(null, null));
		return "recetas/form";
	}

	@PostMapping("/recetas/nueva")
	@Transactional
	public String registrar(@Valid @ModelAttribute("formulario") RecetaForm formulario,
			BindingResult resultado, Authentication autenticacion, Model model) {
		if (formulario.getInsumos() == null || formulario.getInsumos().isEmpty()) {
			resultado.reject("validacion.receta.insumos.obligatorios",
					mensajes.getMessage("validacion.receta.insumos.obligatorios", null, LocaleContextHolder.getLocale()));
		} else {
			Set<Long> insumos = new HashSet<>();
			for (int i = 0; i < formulario.getInsumos().size(); i++) {
				RecetaInsumoForm insumo = formulario.getInsumos().get(i);
				if (insumo.getInsumoId() != null && !insumos.add(insumo.getInsumoId())) {
					String nombre = insumoRepository.findById(insumo.getInsumoId()).map(com.bakerstock.dominio.Insumo::getNombre).orElse("");
					resultado.rejectValue("insumos[" + i + "].insumoId", "validacion.receta.insumo.duplicado",
							new Object[] { nombre },
							mensajes.getMessage("validacion.receta.insumo.duplicado", new Object[] { nombre },
									LocaleContextHolder.getLocale()));
					break;
				}
			}
		}
		if (formulario.getNombre() != null && !formulario.getNombre().isBlank()
				&& recetaRepository.existsByNombreIgnoreCase(formulario.getNombre().trim())) {
			resultado.rejectValue("nombre", "validacion.receta.nombre.duplicado",
					new Object[] { formulario.getNombre().trim() },
					mensajes.getMessage("validacion.receta.nombre.duplicado",
							new Object[] { formulario.getNombre().trim() }, LocaleContextHolder.getLocale()));
		}
		if (resultado.hasErrors()) {
			model.addAttribute("insumos", insumoRepository.buscar(null, null));
			return "recetas/form";
		}

		Usuario usuario = usuarioRepository.findByCorreoIgnoreCase(autenticacion.getName())
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));

		Receta receta = new Receta();
		receta.setNombre(formulario.getNombre().trim());
		receta.setRendimiento(formulario.getRendimiento());
		receta.setUnidadRendimiento(formulario.getUnidadRendimiento().trim());

		for (RecetaInsumoForm insumoForm : formulario.getInsumos()) {
			Insumo insumo = insumoRepository.findById(insumoForm.getInsumoId())
					.orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST));
			RecetaInsumo ri = new RecetaInsumo();
			ri.setReceta(receta);
			ri.setInsumo(insumo);
			ri.setCantidad(insumoForm.getCantidad());
			receta.getInsumos().add(ri);
		}

		Producto producto = new Producto();
		producto.setNombre(receta.getNombre());
		producto.setPrecioVenta(java.math.BigDecimal.ZERO);
		producto.setStock(java.math.BigDecimal.ZERO);
		producto.setReceta(receta);
		receta.setProducto(producto);

		recetaRepository.save(receta);
		eventoAuditoriaRepository.save(EventoAuditoria.registrar(autenticacion.getName(),
				AccionAuditoria.RECETA_CREADA, ResultadoAuditoria.OK, receta.getNombre()));
		return "redirect:/recetas/" + receta.getId();
	}

	@GetMapping("/recetas/{id}")
	public String detalle(@PathVariable("id") Long id, Model model) {
		Receta receta = recetaRepository.findWithInsumosById(id)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
		model.addAttribute("receta", receta);
		model.addAttribute("ultimaProduccion", produccionRepository.findFirstByRecetaOrderByFechaDescIdDesc(receta).orElse(null));
		return "recetas/detalle";
	}
}