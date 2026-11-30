package com.bakerstock.web;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

import org.springframework.validation.BindingResult;
import jakarta.validation.Valid;
import org.springframework.context.MessageSource;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.web.server.ResponseStatusException;

import com.bakerstock.dominio.AccionAuditoria;
import com.bakerstock.dominio.EventoAuditoria;
import com.bakerstock.dominio.Produccion;
import com.bakerstock.dominio.Producto;
import com.bakerstock.dominio.ResultadoAuditoria;
import com.bakerstock.repositorio.EventoAuditoriaRepository;
import com.bakerstock.repositorio.ProduccionRepository;
import com.bakerstock.repositorio.ProductoRepository;
import com.bakerstock.repositorio.UsuarioRepository;

@Controller
public class ProductoController {

	private final ProductoRepository productoRepository;
	private final ProduccionRepository produccionRepository;
	private final UsuarioRepository usuarioRepository;
	private final EventoAuditoriaRepository eventoAuditoriaRepository;
	private final MessageSource mensajes;

	@Value("${bakerstock.alertas.stock-bajo-producto:5}")
	private int umbralStockBajo;

	public ProductoController(ProductoRepository productoRepository, ProduccionRepository produccionRepository,
			UsuarioRepository usuarioRepository, EventoAuditoriaRepository eventoAuditoriaRepository,
			MessageSource mensajes) {
		this.productoRepository = productoRepository;
		this.produccionRepository = produccionRepository;
		this.usuarioRepository = usuarioRepository;
		this.eventoAuditoriaRepository = eventoAuditoriaRepository;
		this.mensajes = mensajes;
	}

	@GetMapping("/productos")
	public String lista(Model model) {
		List<Producto> productos = productoRepository.findAllByOrderByNombreAsc();
		Map<Long, Produccion> ultimaProduccion = new HashMap<>();
		for (Produccion produccion : produccionRepository.findAllByOrderByFechaDescIdDesc()) {
			Long productoId = produccion.getReceta().getProducto().getId();
			ultimaProduccion.putIfAbsent(productoId, produccion);
		}
		model.addAttribute("productos", productos);
		model.addAttribute("ultimaProduccion", ultimaProduccion);
		model.addAttribute("umbralStockBajo", umbralStockBajo);
		return "productos/lista";
	}

	@GetMapping("/productos/{id}/precio")
	public String formularioPrecio(@PathVariable("id") Long id, Model model) {
		Producto producto = productoRepository.findById(id)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
		if (!model.containsAttribute("formulario")) {
			model.addAttribute("formulario", new ProductoPrecioForm());
		}
		model.addAttribute("producto", producto);
		return "productos/precio";
	}

	@PostMapping("/productos/{id}/precio")
	@Transactional
	public String actualizarPrecio(@PathVariable("id") Long id,
			@Valid @ModelAttribute("formulario") ProductoPrecioForm formulario,
			BindingResult resultado, Authentication autenticacion, Model model) {
		Producto producto = productoRepository.findById(id)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
		model.addAttribute("producto", producto);
		if (resultado.hasErrors()) {
			if (formulario.getPrecioVenta() != null && formulario.getPrecioVenta().scale() > 0) {
				resultado.rejectValue("precioVenta", "validacion.precio.entero", null,
						mensajes.getMessage("validacion.precio.entero", null, LocaleContextHolder.getLocale()));
			} else if (formulario.getPrecioVenta() != null && formulario.getPrecioVenta().compareTo(BigDecimal.ZERO) <= 0) {
				resultado.rejectValue("precioVenta", "validacion.precio.positivo",
						new Object[] { FormatoCantidad.numero(formulario.getPrecioVenta()) },
						mensajes.getMessage("validacion.precio.positivo",
								new Object[] { FormatoCantidad.numero(formulario.getPrecioVenta()) },
								LocaleContextHolder.getLocale()));
			}
			return "productos/precio";
		}
		BigDecimal precioVenta = formulario.getPrecioVenta();
		if (precioVenta != null && precioVenta.scale() > 0) {
			resultado.rejectValue("precioVenta", "validacion.precio.entero", null,
					mensajes.getMessage("validacion.precio.entero", null, LocaleContextHolder.getLocale()));
			return "productos/precio";
		}
		if (precioVenta == null || precioVenta.compareTo(BigDecimal.ZERO) <= 0) {
			resultado.rejectValue("precioVenta", "validacion.precio.positivo",
					new Object[] { FormatoCantidad.numero(precioVenta) },
					mensajes.getMessage("validacion.precio.positivo",
							new Object[] { FormatoCantidad.numero(precioVenta) },
							LocaleContextHolder.getLocale()));
			return "productos/precio";
		}
		BigDecimal anterior = producto.getPrecioVenta();
		producto.setPrecioVenta(precioVenta);
		productoRepository.save(producto);
		eventoAuditoriaRepository.save(EventoAuditoria.registrar(autenticacion.getName(),
				AccionAuditoria.PRECIO_PRODUCTO_ACTUALIZADO, ResultadoAuditoria.OK,
				producto.getNombre() + ": " + anterior.stripTrailingZeros().toPlainString()
						+ " -> " + precioVenta.stripTrailingZeros().toPlainString()));
		return "redirect:/productos";
	}
}