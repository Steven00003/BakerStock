package com.bakerstock.web;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;

import com.bakerstock.dominio.AccionAuditoria;
import com.bakerstock.dominio.EventoAuditoria;
import com.bakerstock.dominio.Insumo;
import com.bakerstock.dominio.Lote;
import com.bakerstock.dominio.MovimientoInventario;
import com.bakerstock.dominio.Produccion;
import com.bakerstock.dominio.Producto;
import com.bakerstock.dominio.Receta;
import com.bakerstock.dominio.RecetaInsumo;
import com.bakerstock.dominio.ResultadoAuditoria;
import com.bakerstock.dominio.TipoMovimiento;
import com.bakerstock.dominio.Usuario;
import com.bakerstock.repositorio.EventoAuditoriaRepository;
import com.bakerstock.repositorio.InsumoRepository;
import com.bakerstock.repositorio.LoteRepository;
import com.bakerstock.repositorio.MovimientoInventarioRepository;
import com.bakerstock.repositorio.ProduccionRepository;
import com.bakerstock.repositorio.RecetaRepository;
import com.bakerstock.repositorio.UsuarioRepository;

import org.springframework.context.MessageSource;
import org.springframework.context.i18n.LocaleContextHolder;

import jakarta.validation.Valid;

@Controller
public class ProduccionController {

	private final Clock clock;
	private final ProduccionRepository produccionRepository;
	private final RecetaRepository recetaRepository;
	private final InsumoRepository insumoRepository;
	private final LoteRepository loteRepository;
	private final MovimientoInventarioRepository movimientoRepository;
	private final UsuarioRepository usuarioRepository;
	private final EventoAuditoriaRepository eventoAuditoriaRepository;
	private final MessageSource mensajes;

	public ProduccionController(Clock clock, ProduccionRepository produccionRepository,
			RecetaRepository recetaRepository, InsumoRepository insumoRepository,
			LoteRepository loteRepository, MovimientoInventarioRepository movimientoRepository,
			UsuarioRepository usuarioRepository, EventoAuditoriaRepository eventoAuditoriaRepository,
			MessageSource mensajes) {
		this.clock = clock;
		this.produccionRepository = produccionRepository;
		this.recetaRepository = recetaRepository;
		this.insumoRepository = insumoRepository;
		this.loteRepository = loteRepository;
		this.movimientoRepository = movimientoRepository;
		this.usuarioRepository = usuarioRepository;
		this.eventoAuditoriaRepository = eventoAuditoriaRepository;
		this.mensajes = mensajes;
	}

	@GetMapping("/produccion")
	public String lista(Model model) {
		model.addAttribute("producciones", produccionRepository.findAllByOrderByFechaDescIdDesc());
		return "produccion/lista";
	}

	@GetMapping("/produccion/{id}")
	public String detalle(@PathVariable("id") Long id, Model model) {
		Produccion produccion = produccionRepository.findWithRecetaById(id)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
		List<MovimientoInventario> consumos = movimientoRepository
				.findByReferenciaOrderByFechaAscIdAsc("PRODUCCION:" + id);
		model.addAttribute("produccion", produccion);
		model.addAttribute("consumos", consumos);
		return "produccion/detalle";
	}

	@GetMapping("/produccion/nueva")
	public String nuevo(@RequestParam(name = "recetaId", required = false) Long recetaId, Model model) {
		if (!model.containsAttribute("formulario")) {
			ProduccionForm formulario = new ProduccionForm();
			if (recetaId != null) {
				formulario.setRecetaId(recetaId);
			}
			model.addAttribute("formulario", formulario);
		}
		model.addAttribute("hoy", LocalDate.now(clock));
		model.addAttribute("recetas", recetaRepository.findAllByOrderByNombreAsc());
		return "produccion/form";
	}

	@PostMapping("/produccion/nueva")
	@Transactional
	public String registrar(@Valid @ModelAttribute("formulario") ProduccionForm formulario,
			BindingResult resultado, Authentication autenticacion, Model model) {
		List<Receta> recetas = recetaRepository.findAllByOrderByNombreAsc();
		model.addAttribute("recetas", recetas);

		if (resultado.hasErrors()) {
			model.addAttribute("hoy", LocalDate.now(clock));
			return "produccion/form";
		}

		Receta receta = recetaRepository.findWithInsumosById(formulario.getRecetaId())
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST));
		BigDecimal cantidadObtenida = formulario.getCantidadObtenida();
		BigDecimal rendimiento = receta.getRendimiento();

		LocalDate hoy = LocalDate.now(clock);

		// Calcular requerimientos, costos y validar stock antes de tocar nada.
		List<String> faltantes = new ArrayList<>();
		List<BigDecimal> requeridos = new ArrayList<>();
		BigDecimal costoTotal = BigDecimal.ZERO;
		for (RecetaInsumo ri : receta.getInsumos()) {
			BigDecimal requerido = ri.getCantidad()
					.multiply(cantidadObtenida)
					.divide(rendimiento, 6, RoundingMode.HALF_UP);
			requeridos.add(requerido);
			Insumo insumo = insumoRepository.findWithLotesById(ri.getInsumo().getId())
					.orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST));
			BigDecimal disponible = insumo.stockUtilizable(hoy);
			if (disponible.compareTo(requerido) < 0) {
				BigDecimal faltante = requerido.subtract(disponible);
				String mensaje = mensajes.getMessage("validacion.produccion.stock",
						new Object[] {
								ri.getInsumo().getNombre(),
								FormatoCantidad.conUnidad(requerido, ri.getInsumo()),
								FormatoCantidad.conUnidad(disponible, ri.getInsumo()),
								FormatoCantidad.conUnidad(faltante, ri.getInsumo()) },
						LocaleContextHolder.getLocale());
				faltantes.add(mensaje);
			}

			BigDecimal restanteCosto = requerido;
			for (Lote lote : insumo.getLotes()) {
				if (restanteCosto.compareTo(BigDecimal.ZERO) <= 0) {
					break;
				}
				if (lote.estaVencido(hoy) || lote.getCantidadActual().compareTo(BigDecimal.ZERO) <= 0) {
					continue;
				}
				BigDecimal consumir = restanteCosto.min(lote.getCantidadActual());
				costoTotal = costoTotal.add(consumir.multiply(lote.getCostoUnitario()));
				restanteCosto = restanteCosto.subtract(consumir);
			}
		}
		if (!faltantes.isEmpty()) {
			for (String mensaje : faltantes) {
				resultado.reject("STOCK_INSUFICIENTE", mensaje);
			}
			model.addAttribute("hoy", hoy);
			return "produccion/form";
		}

		Usuario usuario = usuarioRepository.findByCorreoIgnoreCase(autenticacion.getName())
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));

		Produccion produccion = new Produccion();
		produccion.setReceta(receta);
		produccion.setCantidadObtenida(cantidadObtenida);
		produccion.setFecha(LocalDate.now(clock));
		produccion.setUsuario(usuario);
		produccion.setCostoTotal(costoTotal.setScale(0, RoundingMode.HALF_UP));
		produccion.setCostoUnitario(costoTotal.divide(cantidadObtenida, 2, RoundingMode.HALF_UP));
		produccionRepository.save(produccion);

		// Consumo por FEFO y movimientos.
		for (int i = 0; i < receta.getInsumos().size(); i++) {
			RecetaInsumo ri = receta.getInsumos().get(i);
			BigDecimal requerido = requeridos.get(i);
			Insumo insumo = insumoRepository.findWithLotesById(ri.getInsumo().getId())
					.orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST));

			BigDecimal restante = requerido;
			BigDecimal saldo = insumo.stockTotal();
			for (Lote lote : insumo.getLotes()) {
				if (restante.compareTo(BigDecimal.ZERO) <= 0) {
					break;
				}
				if (lote.estaVencido(hoy) || lote.getCantidadActual().compareTo(BigDecimal.ZERO) <= 0) {
					continue;
				}
				BigDecimal consumir = restante.min(lote.getCantidadActual());
				lote.setCantidadActual(lote.getCantidadActual().subtract(consumir));
				loteRepository.save(lote);

				saldo = saldo.subtract(consumir);
				MovimientoInventario movimiento = new MovimientoInventario();
				movimiento.setInsumo(insumo);
				movimiento.setLote(lote);
				movimiento.setTipo(TipoMovimiento.SALIDA);
				movimiento.setMotivo("PRODUCCION");
				movimiento.setCantidad(consumir);
				movimiento.setSaldoResultante(saldo);
				movimiento.setFecha(LocalDateTime.now(clock));
				movimiento.setReferencia("PRODUCCION:" + produccion.getId());
				movimiento.setUsuario(usuario);
				movimientoRepository.save(movimiento);

				restante = restante.subtract(consumir);
			}
		}

		Producto producto = receta.getProducto();
		boolean sinPrecio = false;
		if (producto == null) {
			producto = new Producto();
			producto.setNombre(receta.getNombre());
			producto.setPrecioVenta(BigDecimal.ZERO);
			producto.setStock(BigDecimal.ZERO);
			producto.setReceta(receta);
			receta.setProducto(producto);
			sinPrecio = true;
		} else {
			sinPrecio = producto.getPrecioVenta().compareTo(BigDecimal.ZERO) <= 0;
		}
		producto.setStock(producto.getStock().add(cantidadObtenida));
		// save through receta cascade
		recetaRepository.save(receta);

		eventoAuditoriaRepository.save(EventoAuditoria.registrar(autenticacion.getName(),
				AccionAuditoria.PRODUCCION_REGISTRADA, ResultadoAuditoria.OK,
				receta.getNombre() + " x" + cantidadObtenida.stripTrailingZeros().toPlainString()));
		if (sinPrecio) {
			return "redirect:/produccion/" + produccion.getId() + "?sinPrecio=" + producto.getId();
		}
		return "redirect:/produccion";
	}
}