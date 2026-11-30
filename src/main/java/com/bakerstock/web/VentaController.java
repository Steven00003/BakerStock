package com.bakerstock.web;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.beans.factory.annotation.Value;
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
import com.bakerstock.dominio.EstadoVenta;
import com.bakerstock.dominio.EventoAuditoria;
import com.bakerstock.dominio.Producto;
import com.bakerstock.dominio.ResultadoAuditoria;
import com.bakerstock.dominio.Usuario;
import com.bakerstock.dominio.Venta;
import com.bakerstock.dominio.VentaLinea;
import com.bakerstock.repositorio.EventoAuditoriaRepository;
import com.bakerstock.repositorio.ProductoRepository;
import com.bakerstock.repositorio.UsuarioRepository;
import com.bakerstock.repositorio.VentaRepository;

import org.springframework.context.MessageSource;
import org.springframework.context.i18n.LocaleContextHolder;

import jakarta.validation.Valid;

@Controller
public class VentaController {

	private final Clock clock;
	private final VentaRepository ventaRepository;
	private final ProductoRepository productoRepository;
	private final UsuarioRepository usuarioRepository;
	private final EventoAuditoriaRepository eventoAuditoriaRepository;
	private final MessageSource mensajes;
	private final Dinero dinero;

	@Value("${bakerstock.descuento-maximo-directo:10}")
	private int umbralDescuentoDirecto;

	public VentaController(Clock clock, VentaRepository ventaRepository, ProductoRepository productoRepository,
			UsuarioRepository usuarioRepository, EventoAuditoriaRepository eventoAuditoriaRepository,
			MessageSource mensajes, Dinero dinero) {
		this.clock = clock;
		this.ventaRepository = ventaRepository;
		this.productoRepository = productoRepository;
		this.usuarioRepository = usuarioRepository;
		this.eventoAuditoriaRepository = eventoAuditoriaRepository;
		this.mensajes = mensajes;
		this.dinero = dinero;
	}

	@GetMapping("/ventas")
	public String lista(Model model) {
		model.addAttribute("ventas", ventaRepository.findAllByOrderByFechaDescIdDesc());
		return "ventas/lista";
	}

	@GetMapping("/ventas/nueva")
	public String nuevo(Model model) {
		if (!model.containsAttribute("formulario")) {
			model.addAttribute("formulario", new VentaForm());
		}
		model.addAttribute("productos", productoRepository.findAllByOrderByNombreAsc().stream()
				.filter(p -> p.getStock().compareTo(BigDecimal.ZERO) > 0)
				.toList());
		return "ventas/form";
	}

	@PostMapping("/ventas/nueva")
	@Transactional
	public String registrar(@Valid @ModelAttribute("formulario") VentaForm formulario,
			BindingResult resultado, Authentication autenticacion, Model model) {
		List<Producto> productosDisponibles = productoRepository.findAllByOrderByNombreAsc().stream()
				.filter(p -> p.getStock().compareTo(BigDecimal.ZERO) > 0)
				.toList();
		model.addAttribute("productos", productosDisponibles);

		if (formulario.getLineas() == null || formulario.getLineas().isEmpty()) {
			resultado.reject("validacion.venta.lineas.obligatorias",
					mensajes.getMessage("validacion.venta.lineas.obligatorias", null, LocaleContextHolder.getLocale()));
		} else {
			Set<Long> productos = new HashSet<>();
			for (int i = 0; i < formulario.getLineas().size(); i++) {
				VentaLineaForm linea = formulario.getLineas().get(i);
				if (linea.getProductoId() != null && !productos.add(linea.getProductoId())) {
					String nombre = productoRepository.findById(linea.getProductoId()).map(com.bakerstock.dominio.Producto::getNombre).orElse("");
					resultado.rejectValue("lineas[" + i + "].productoId", "validacion.venta.producto.duplicado",
							new Object[] { nombre },
							mensajes.getMessage("validacion.venta.producto.duplicado", new Object[] { nombre },
									LocaleContextHolder.getLocale()));
					break;
				}
			}
		}
		if (resultado.hasErrors()) {
			return "ventas/form";
		}

		// Validar stock antes de cambiar nada.
		for (int i = 0; i < formulario.getLineas().size(); i++) {
			VentaLineaForm linea = formulario.getLineas().get(i);
			Producto producto = productoRepository.findById(linea.getProductoId())
					.orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST));
			if (producto.getPrecioVenta().compareTo(BigDecimal.ZERO) <= 0) {
				String mensaje = mensajes.getMessage("validacion.venta.producto.sin.precio",
						new Object[] { producto.getNombre() }, LocaleContextHolder.getLocale());
				resultado.rejectValue("lineas[" + i + "].productoId", "validacion.venta.producto.sin.precio", mensaje);
				continue;
			}
			if (linea.getCantidad().compareTo(producto.getStock()) > 0) {
				BigDecimal faltante = linea.getCantidad().subtract(producto.getStock());
				String mensaje = mensajes.getMessage("validacion.venta.stock",
						new Object[] { producto.getNombre(),
								FormatoCantidad.conUnidadProducto(linea.getCantidad()),
								FormatoCantidad.conUnidadProducto(producto.getStock()),
								FormatoCantidad.conUnidadProducto(faltante) },
						LocaleContextHolder.getLocale());
				resultado.rejectValue("lineas[" + i + "].cantidad", "STOCK_INSUFICIENTE", mensaje);
			}
		}
		if (resultado.hasErrors()) {
			return "ventas/form";
		}

		Usuario cajero = usuarioRepository.findByCorreoIgnoreCase(autenticacion.getName())
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));

		BigDecimal descuento = formulario.getDescuentoPorcentaje() == null ? BigDecimal.ZERO : formulario.getDescuentoPorcentaje();
		BigDecimal subtotalTotal = BigDecimal.ZERO;
		for (VentaLineaForm lineaForm : formulario.getLineas()) {
			Producto producto = productoRepository.findById(lineaForm.getProductoId())
					.orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST));
			subtotalTotal = subtotalTotal.add(producto.getPrecioVenta().multiply(lineaForm.getCantidad()));
		}
		BigDecimal factor = BigDecimal.ONE.subtract(descuento.divide(new BigDecimal("100"), 6, RoundingMode.HALF_UP));
		BigDecimal total = subtotalTotal.multiply(factor).setScale(0, RoundingMode.HALF_UP);

		Venta venta = new Venta();
		venta.setFecha(LocalDate.now(clock));
		venta.setCajero(cajero);
		venta.setDescuentoPorcentaje(descuento);
		venta.setTotal(total);

		for (VentaLineaForm lineaForm : formulario.getLineas()) {
			Producto producto = productoRepository.findById(lineaForm.getProductoId())
					.orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST));
			BigDecimal subtotal = producto.getPrecioVenta().multiply(lineaForm.getCantidad());

			VentaLinea linea = new VentaLinea();
			linea.setVenta(venta);
			linea.setProducto(producto);
			linea.setCantidad(lineaForm.getCantidad());
			linea.setPrecioUnitario(producto.getPrecioVenta());
			linea.setSubtotal(subtotal);
			venta.getLineas().add(linea);
		}

		if (descuento.compareTo(new BigDecimal(umbralDescuentoDirecto)) <= 0) {
			venta.setEstado(EstadoVenta.REGISTRADA);
			for (VentaLinea linea : venta.getLineas()) {
				Producto producto = linea.getProducto();
				producto.setStock(producto.getStock().subtract(linea.getCantidad()));
				productoRepository.save(producto);
			}
			ventaRepository.save(venta);
			eventoAuditoriaRepository.save(EventoAuditoria.registrar(autenticacion.getName(),
					AccionAuditoria.VENTA_REGISTRADA, ResultadoAuditoria.OK,
					"Venta " + venta.getId() + " total " + total.stripTrailingZeros().toPlainString()));
		} else {
			venta.setEstado(EstadoVenta.PENDIENTE_AUTORIZACION);
			ventaRepository.save(venta);
			eventoAuditoriaRepository.save(EventoAuditoria.registrar(autenticacion.getName(),
					AccionAuditoria.VENTA_PENDIENTE_AUTORIZACION, ResultadoAuditoria.OK,
					"Venta " + venta.getId() + " descuento " + descuento.stripTrailingZeros().toPlainString() + "%"));
		}
		return "redirect:/ventas/" + venta.getId();
	}

	@GetMapping("/ventas.csv")
	public ResponseEntity<byte[]> exportarCsv(Authentication autenticacion) {
		boolean admin = autenticacion.getAuthorities().stream().anyMatch(a -> "ROLE_ADMINISTRADOR".equals(a.getAuthority()));
		String correo = autenticacion.getName();
		StringBuilder csv = new StringBuilder();
		csv.append(CsvExportador.fila(List.of("venta", "fecha", "cajero", "estado", "producto", "cantidad", "precio unitario", "subtotal", "descuento", "total")));
		int filas = 0;
		for (Venta venta : ventaRepository.findAllByOrderByFechaDescIdDesc()) {
			if (!admin && !venta.getCajero().getCorreo().equals(correo)) {
				continue;
			}
			for (VentaLinea linea : venta.getLineas()) {
				csv.append(CsvExportador.fila(List.of(
						String.valueOf(venta.getId()),
						venta.getFecha().toString(),
						venta.getCajero().getCorreo(),
						venta.getEstado().name(),
						linea.getProducto().getNombre(),
						dinero.numeroPlano(linea.getCantidad()),
						dinero.numeroPlano(linea.getPrecioUnitario()),
						dinero.numeroPlano(linea.getSubtotal()),
						dinero.numeroPlano(venta.getDescuentoPorcentaje()),
						dinero.numeroPlano(venta.getTotal()))));
				filas++;
			}
		}
		eventoAuditoriaRepository.save(EventoAuditoria.registrar(autenticacion.getName(),
				AccionAuditoria.EXPORTACION_GENERADA, ResultadoAuditoria.OK,
				"Ventas: " + filas + " filas"));
		String nombre = "ventas-" + LocalDate.now(clock) + ".csv";
		return ResponseEntity.ok()
				.header(HttpHeaders.CONTENT_TYPE, "text/csv; charset=UTF-8")
				.header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + nombre + "\"")
				.body(CsvExportador.bytes(csv.toString()));
	}

	@GetMapping("/ventas/{id}")
	public String detalle(@PathVariable("id") Long id, Model model) {
		Venta venta = ventaRepository.findWithLineasById(id)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
		model.addAttribute("hoy", LocalDate.now(clock));
		model.addAttribute("venta", venta);
		return "ventas/detalle";
	}

	@GetMapping("/ventas/{id}/ticket")
	public String ticket(@PathVariable("id") Long id, Authentication autenticacion, Model model) {
		Venta venta = ventaRepository.findWithLineasById(id)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));

		boolean administrador = autenticacion.getAuthorities().stream()
				.anyMatch(a -> "ROLE_ADMINISTRADOR".equals(a.getAuthority()));
		if (!administrador && !venta.getCajero().getCorreo().equalsIgnoreCase(autenticacion.getName())) {
			throw new AccessDeniedException("El Cajero solo puede imprimir sus propias ventas");
		}

		BigDecimal subtotal = venta.getLineas().stream()
				.map(VentaLinea::getSubtotal)
				.reduce(BigDecimal.ZERO, BigDecimal::add);
		BigDecimal descuentoImporte = subtotal.subtract(venta.getTotal());
		String descuentoTexto = descuentoImporte.signum() > 0
				? "-" + dinero.pesos(descuentoImporte)
				: dinero.pesos(descuentoImporte);

		model.addAttribute("venta", venta);
		model.addAttribute("subtotal", subtotal);
		model.addAttribute("descuentoTexto", descuentoTexto);
		model.addAttribute("descuentoPorcentajeTexto",
				venta.getDescuentoPorcentaje().stripTrailingZeros().toPlainString() + "%");
		model.addAttribute("fechaTexto", venta.getFecha().format(DateTimeFormatter.ofPattern("dd/MM/yyyy")));
		model.addAttribute("puedeImprimir", venta.getEstado() == EstadoVenta.REGISTRADA);
		return "ventas/ticket";
	}

	@GetMapping("/ventas/pendientes")
	public String pendientes(Model model) {
		model.addAttribute("ventas", ventaRepository.findAllByOrderByFechaDescIdDesc().stream()
				.filter(v -> v.getEstado() == EstadoVenta.PENDIENTE_AUTORIZACION)
				.toList());
		return "ventas/pendientes";
	}

	@PostMapping("/ventas/{id}/autorizacion")
	@Transactional
	public String autorizar(@PathVariable("id") Long id,
			@RequestParam("decision") String decision,
			@RequestParam(name = "motivo", required = false) String motivo,
			Authentication autenticacion, Model model) {
		Venta venta = ventaRepository.findWithLineasById(id)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));

		if (venta.getEstado() != EstadoVenta.PENDIENTE_AUTORIZACION) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "La venta ya fue decidida");
		}

		Usuario autorizador = usuarioRepository.findByCorreoIgnoreCase(autenticacion.getName())
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));

		if ("RECHAZAR".equalsIgnoreCase(decision)) {
			if (motivo == null || motivo.isBlank()) {
				model.addAttribute("ventas", ventaRepository.findAllByOrderByFechaDescIdDesc().stream()
						.filter(v -> v.getEstado() == EstadoVenta.PENDIENTE_AUTORIZACION)
						.toList());
				model.addAttribute("error", mensajes.getMessage("validacion.venta.motivo.obligatorio", null,
						LocaleContextHolder.getLocale()));
				return "ventas/pendientes";
			}
			venta.setEstado(EstadoVenta.RECHAZADA);
			venta.setMotivoRechazo(motivo.trim());
			venta.setAutorizadoPor(autorizador);
			venta.setFechaAutorizacion(LocalDateTime.now(clock));
			ventaRepository.save(venta);
			eventoAuditoriaRepository.save(EventoAuditoria.registrar(autenticacion.getName(),
					AccionAuditoria.VENTA_RECHAZADA, ResultadoAuditoria.OK,
					"Venta " + venta.getId() + " motivo " + motivo.trim()));
			return "redirect:/ventas/" + id;
		}

		if (!"AUTORIZAR".equalsIgnoreCase(decision)) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Decisión no válida");
		}

		for (VentaLinea linea : venta.getLineas()) {
			Producto producto = productoRepository.findById(linea.getProducto().getId())
					.orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST));
			if (linea.getCantidad().compareTo(producto.getStock()) > 0) {
				model.addAttribute("ventas", ventaRepository.findAllByOrderByFechaDescIdDesc().stream()
						.filter(v -> v.getEstado() == EstadoVenta.PENDIENTE_AUTORIZACION)
						.toList());
				BigDecimal faltante = linea.getCantidad().subtract(producto.getStock());
				String mensaje = mensajes.getMessage("validacion.venta.stock",
						new Object[] { producto.getNombre(),
								FormatoCantidad.conUnidadProducto(linea.getCantidad()),
								FormatoCantidad.conUnidadProducto(producto.getStock()),
								FormatoCantidad.conUnidadProducto(faltante) },
						LocaleContextHolder.getLocale());
				model.addAttribute("error", mensaje);
				return "ventas/pendientes";
			}
		}

		for (VentaLinea linea : venta.getLineas()) {
			Producto producto = productoRepository.findById(linea.getProducto().getId())
					.orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST));
			producto.setStock(producto.getStock().subtract(linea.getCantidad()));
			productoRepository.save(producto);
		}
		venta.setEstado(EstadoVenta.REGISTRADA);
		venta.setAutorizadoPor(autorizador);
		venta.setFechaAutorizacion(LocalDateTime.now(clock));
		ventaRepository.save(venta);
		eventoAuditoriaRepository.save(EventoAuditoria.registrar(autenticacion.getName(),
				AccionAuditoria.VENTA_AUTORIZADA, ResultadoAuditoria.OK,
				"Venta " + venta.getId()));
		return "redirect:/ventas/" + id;
	}
}