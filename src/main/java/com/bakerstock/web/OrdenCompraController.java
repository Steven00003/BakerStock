package com.bakerstock.web;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashSet;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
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

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;

import com.bakerstock.dominio.AccionAuditoria;
import com.bakerstock.dominio.DetalleOrdenCompra;
import com.bakerstock.dominio.EstadoOrdenCompra;
import com.bakerstock.dominio.EventoAuditoria;
import com.bakerstock.dominio.Insumo;
import com.bakerstock.dominio.Lote;
import com.bakerstock.dominio.MovimientoInventario;
import com.bakerstock.dominio.OrdenCompra;
import com.bakerstock.dominio.Proveedor;
import com.bakerstock.dominio.ResultadoAuditoria;
import com.bakerstock.dominio.TipoMovimiento;
import com.bakerstock.dominio.Usuario;
import com.bakerstock.repositorio.EventoAuditoriaRepository;
import com.bakerstock.repositorio.InsumoRepository;
import com.bakerstock.repositorio.LoteRepository;
import com.bakerstock.repositorio.MovimientoInventarioRepository;
import com.bakerstock.repositorio.OrdenCompraRepository;
import com.bakerstock.repositorio.ProveedorRepository;
import com.bakerstock.repositorio.UsuarioRepository;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.MessageSource;
import org.springframework.context.i18n.LocaleContextHolder;

import jakarta.validation.Valid;

@Controller
public class OrdenCompraController {

	private final Clock clock;
	private final OrdenCompraRepository ordenCompraRepository;
	private final ProveedorRepository proveedorRepository;
	private final InsumoRepository insumoRepository;
	private final LoteRepository loteRepository;
	private final MovimientoInventarioRepository movimientoRepository;
	private final UsuarioRepository usuarioRepository;
	private final EventoAuditoriaRepository eventoAuditoriaRepository;
	private final MessageSource mensajes;
	private final Dinero dinero;

	@Value("${bakerstock.compras.monto-sin-autorizacion:0}")
	private int montoSinAutorizacion;

	public OrdenCompraController(Clock clock, OrdenCompraRepository ordenCompraRepository,
			ProveedorRepository proveedorRepository, InsumoRepository insumoRepository,
			LoteRepository loteRepository, MovimientoInventarioRepository movimientoRepository,
			UsuarioRepository usuarioRepository, EventoAuditoriaRepository eventoAuditoriaRepository,
			MessageSource mensajes, Dinero dinero) {
		this.clock = clock;
		this.ordenCompraRepository = ordenCompraRepository;
		this.proveedorRepository = proveedorRepository;
		this.insumoRepository = insumoRepository;
		this.loteRepository = loteRepository;
		this.movimientoRepository = movimientoRepository;
		this.usuarioRepository = usuarioRepository;
		this.eventoAuditoriaRepository = eventoAuditoriaRepository;
		this.mensajes = mensajes;
		this.dinero = dinero;
	}

	@GetMapping("/compras")
	public String lista(Model model) {
		model.addAttribute("ordenes", ordenCompraRepository.findAllByOrderByFechaDescIdDesc());
		return "compras/lista";
	}

	@GetMapping("/compras/nueva")
	public String nuevo(Model model,
			@RequestParam(name = "proveedorId", required = false) Long proveedorId,
			@RequestParam(name = "insumoId", required = false) List<Long> insumoIds,
			@RequestParam(name = "cantidad", required = false) List<BigDecimal> cantidades,
			@RequestParam(name = "costoUnitario", required = false) List<BigDecimal> costos) {
		if (!model.containsAttribute("formulario")) {
			OrdenCompraForm formulario = new OrdenCompraForm();
			formulario.setProveedorId(proveedorId);
			if (insumoIds != null && !insumoIds.isEmpty()) {
				List<DetalleOrdenForm> detalles = new ArrayList<>();
				int total = Math.min(insumoIds.size(), Math.min(
						cantidades == null ? 0 : cantidades.size(),
						costos == null ? 0 : costos.size()));
				for (int i = 0; i < total; i++) {
					DetalleOrdenForm detalle = new DetalleOrdenForm();
					detalle.setInsumoId(insumoIds.get(i));
					detalle.setCantidad(cantidades.get(i));
					detalle.setCostoUnitario(costos.get(i));
					detalles.add(detalle);
				}
				formulario.setDetalles(detalles);
			}
			model.addAttribute("formulario", formulario);
		}
		cargarCatalogos(model);
		return "compras/form";
	}

	@PostMapping("/compras/nueva")
	@Transactional
	public String registrar(@Valid @ModelAttribute("formulario") OrdenCompraForm formulario,
			BindingResult resultado, Authentication autenticacion, Model model) {
		if (formulario.getDetalles() == null || formulario.getDetalles().isEmpty()) {
			resultado.reject("validacion.orden.detalles.obligatorios",
					mensajes.getMessage("validacion.orden.detalles.obligatorios", null, LocaleContextHolder.getLocale()));
		} else {
			Set<Long> insumos = new HashSet<>();
			for (int i = 0; i < formulario.getDetalles().size(); i++) {
				DetalleOrdenForm detalle = formulario.getDetalles().get(i);
				if (detalle.getInsumoId() != null && !insumos.add(detalle.getInsumoId())) {
					String nombre = insumoRepository.findById(detalle.getInsumoId()).map(com.bakerstock.dominio.Insumo::getNombre).orElse("");
					resultado.rejectValue("detalles[" + i + "].insumoId", "validacion.orden.insumo.duplicado",
							new Object[] { nombre },
							mensajes.getMessage("validacion.orden.insumo.duplicado", new Object[] { nombre },
									LocaleContextHolder.getLocale()));
					break;
				}
			}
		}
		if (resultado.hasErrors()) {
			cargarCatalogos(model);
			return "compras/form";
		}

		Proveedor proveedor = proveedorRepository.findById(formulario.getProveedorId())
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST));
		Usuario usuario = usuarioRepository.findByCorreoIgnoreCase(autenticacion.getName())
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));

		OrdenCompra orden = new OrdenCompra();
		orden.setProveedor(proveedor);
		orden.setFecha(formulario.getFecha());
		orden.setCreadaPor(usuario);

		for (DetalleOrdenForm detalleForm : formulario.getDetalles()) {
			Insumo insumo = insumoRepository.findById(detalleForm.getInsumoId())
					.orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST));
			DetalleOrdenCompra detalle = new DetalleOrdenCompra();
			detalle.setOrdenCompra(orden);
			detalle.setInsumo(insumo);
			detalle.setCantidad(detalleForm.getCantidad());
			detalle.setCostoUnitario(detalleForm.getCostoUnitario());
			orden.getDetalles().add(detalle);
		}
		orden.recalcularMontoTotal();
		BigDecimal montoTotal = orden.getMontoTotal();
		orden.setEstado(montoTotal.compareTo(new BigDecimal(montoSinAutorizacion)) <= 0
				? EstadoOrdenCompra.AUTORIZADA : EstadoOrdenCompra.PENDIENTE_AUTORIZACION);
		ordenCompraRepository.save(orden);
		eventoAuditoriaRepository.save(EventoAuditoria.registrar(autenticacion.getName(),
				AccionAuditoria.ORDEN_COMPRA_CREADA, ResultadoAuditoria.OK, proveedor.getNombre()));
		return "redirect:/compras/" + orden.getId();
	}

	@GetMapping("/compras/por-autorizar")
	public String porAutorizar(Model model) {
		model.addAttribute("ordenes", ordenCompraRepository.findByEstadoOrderByFechaDescIdDesc(EstadoOrdenCompra.PENDIENTE_AUTORIZACION));
		return "compras/por-autorizar";
	}

	@GetMapping("/compras/por-recibir")
	public String porRecibir(Model model) {
		model.addAttribute("ordenes", ordenCompraRepository.findByEstadoOrderByFechaDescIdDesc(EstadoOrdenCompra.AUTORIZADA));
		return "compras/por-recibir";
	}

	@PostMapping("/compras/{id}/autorizacion")
	@Transactional
	public String autorizar(@PathVariable("id") Long id,
			@RequestParam("decision") String decision,
			@RequestParam(name = "motivo", required = false) String motivo,
			Authentication autenticacion, Model model) {
		OrdenCompra orden = ordenCompraRepository.findWithDetallesById(id)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));

		if (orden.getEstado() != EstadoOrdenCompra.PENDIENTE_AUTORIZACION) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
					mensajes.getMessage("validacion.orden.ya.decidida", null, LocaleContextHolder.getLocale()));
		}

		Usuario autorizador = usuarioRepository.findByCorreoIgnoreCase(autenticacion.getName())
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));

		if ("RECHAZAR".equalsIgnoreCase(decision)) {
			if (motivo == null || motivo.isBlank()) {
				model.addAttribute("ordenes", ordenCompraRepository.findByEstadoOrderByFechaDescIdDesc(EstadoOrdenCompra.PENDIENTE_AUTORIZACION));
				model.addAttribute("error", mensajes.getMessage("validacion.orden.motivo.rechazo", null, LocaleContextHolder.getLocale()));
				return "compras/por-autorizar";
			}
			orden.setEstado(EstadoOrdenCompra.RECHAZADA);
			orden.setDecididaPor(autorizador);
			orden.setFechaDecision(LocalDateTime.now(clock));
			orden.setMotivoRechazo(motivo.trim());
			ordenCompraRepository.save(orden);
			eventoAuditoriaRepository.save(EventoAuditoria.registrar(autenticacion.getName(),
					AccionAuditoria.ORDEN_COMPRA_RECHAZADA, ResultadoAuditoria.OK,
					"Orden " + orden.getId() + " motivo " + motivo.trim()));
			return "redirect:/compras/" + id;
		}

		if (!"AUTORIZAR".equalsIgnoreCase(decision)) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
					mensajes.getMessage("validacion.orden.decision.invalida", null, LocaleContextHolder.getLocale()));
		}

		orden.setEstado(EstadoOrdenCompra.AUTORIZADA);
		orden.setDecididaPor(autorizador);
		orden.setFechaDecision(LocalDateTime.now(clock));
		ordenCompraRepository.save(orden);
		eventoAuditoriaRepository.save(EventoAuditoria.registrar(autenticacion.getName(),
				AccionAuditoria.ORDEN_COMPRA_AUTORIZADA, ResultadoAuditoria.OK,
				"Orden " + orden.getId()));
		return "redirect:/compras/" + id;
	}

	@GetMapping("/compras/{id}")
	public String detalle(@PathVariable("id") Long id, Model model) {
		OrdenCompra orden = ordenCompraRepository.findWithDetallesById(id)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
		model.addAttribute("orden", orden);
		return "compras/detalle";
	}

	@GetMapping("/compras/{id}/recepcion")
	public String formularioRecepcion(@PathVariable("id") Long id, Model model) {
		OrdenCompra orden = ordenCompraRepository.findWithDetallesById(id)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
		if (orden.getEstado() != EstadoOrdenCompra.AUTORIZADA) {
			return "redirect:/compras/" + id;
		}
		RecepcionCompraForm formulario = new RecepcionCompraForm();
		for (DetalleOrdenCompra detalle : orden.getDetalles()) {
			RecepcionDetalleForm fila = new RecepcionDetalleForm();
			fila.setCantidad(detalle.getCantidad());
			fila.setCostoUnitario(detalle.getCostoUnitario());
			fila.setNumeroLote("LOTE-" + orden.getId() + "-" + (formulario.getDetalles().size() + 1));
			formulario.getDetalles().add(fila);
		}
		model.addAttribute("formulario", formulario);
		model.addAttribute("orden", orden);
		return "compras/recepcion";
	}

	@PostMapping("/compras/{id}/recepcion")
	@Transactional
	public String registrarRecepcion(@PathVariable("id") Long id,
			@Valid @ModelAttribute("formulario") RecepcionCompraForm formulario,
			BindingResult resultado, Authentication autenticacion, Model model) {
		OrdenCompra orden = ordenCompraRepository.findWithDetallesById(id)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
		model.addAttribute("orden", orden);

		if (orden.getEstado() == EstadoOrdenCompra.RECIBIDA) {
			resultado.reject("validacion.orden.ya.recibida",
					mensajes.getMessage("validacion.orden.ya.recibida", null, LocaleContextHolder.getLocale()));
			return "compras/recepcion";
		}
		if (orden.getEstado() == EstadoOrdenCompra.RECHAZADA) {
			resultado.reject("validacion.orden.rechazada",
					mensajes.getMessage("validacion.orden.rechazada", null, LocaleContextHolder.getLocale()));
			return "compras/recepcion";
		}
		if (orden.getEstado() != EstadoOrdenCompra.AUTORIZADA) {
			resultado.reject("validacion.orden.no.autorizada",
					mensajes.getMessage("validacion.orden.no.autorizada", null, LocaleContextHolder.getLocale()));
			return "compras/recepcion";
		}
		if (formulario.getDetalles() == null || formulario.getDetalles().isEmpty()
				|| formulario.getDetalles().size() != orden.getDetalles().size()) {
			resultado.reject("validacion.orden.recepcion.filas",
					mensajes.getMessage("validacion.orden.recepcion.filas", null, LocaleContextHolder.getLocale()));
		} else {
			LocalDate hoy = LocalDate.now(clock);
			for (int i = 0; i < formulario.getDetalles().size(); i++) {
				RecepcionDetalleForm fila = formulario.getDetalles().get(i);
				String insumo = orden.getDetalles().get(i).getInsumo().getNombre();
				if (fila.getFechaVencimiento() == null) {
					resultado.rejectValue("detalles[" + i + "].fechaVencimiento",
							"validacion.orden.recepcion.vencimiento.obligatoria", null,
							mensajes.getMessage("validacion.orden.recepcion.vencimiento.obligatoria", null,
									LocaleContextHolder.getLocale()));
				} else if (fila.getFechaVencimiento().isBefore(hoy)) {
					String mensaje = mensajes.getMessage("validacion.recepcion.vencimiento.pasado",
							new Object[] { insumo, FormatoCantidad.fecha(fila.getFechaVencimiento()),
									FormatoCantidad.fecha(hoy) },
							LocaleContextHolder.getLocale());
					resultado.rejectValue("detalles[" + i + "].fechaVencimiento",
							"validacion.recepcion.vencimiento.pasado", mensaje);
				}
			}
		}
		if (resultado.hasErrors()) {
			return "compras/recepcion";
		}

		Usuario usuario = usuarioRepository.findByCorreoIgnoreCase(autenticacion.getName())
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));

		for (int i = 0; i < orden.getDetalles().size(); i++) {
			DetalleOrdenCompra detalle = orden.getDetalles().get(i);
			RecepcionDetalleForm fila = formulario.getDetalles().get(i);
			String numeroLote = (fila.getNumeroLote() == null || fila.getNumeroLote().isBlank())
					? "LOTE-" + orden.getId() + "-" + (i + 1) : fila.getNumeroLote().trim();

			Lote lote = new Lote();
			lote.setInsumo(detalle.getInsumo());
			lote.setProveedor(orden.getProveedor());
			lote.setNumeroLote(numeroLote);
			lote.setCantidadInicial(fila.getCantidad());
			lote.setCantidadActual(fila.getCantidad());
			lote.setCostoUnitario(fila.getCostoUnitario());
			lote.setFechaRecepcion(LocalDate.now(clock));
			lote.setFechaVencimiento(fila.getFechaVencimiento());
			Insumo insumo = insumoRepository.findWithLotesById(detalle.getInsumo().getId())
					.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
			BigDecimal saldo = insumo.stockTotal().add(fila.getCantidad());

			loteRepository.save(lote);

			MovimientoInventario movimiento = new MovimientoInventario();
			movimiento.setInsumo(insumo);
			movimiento.setLote(lote);
			movimiento.setTipo(TipoMovimiento.ENTRADA);
			movimiento.setMotivo("RECEPCION");
			movimiento.setCantidad(fila.getCantidad());
			movimiento.setSaldoResultante(saldo);
			movimiento.setFecha(LocalDateTime.now(clock));
			movimiento.setReferencia("OC-" + orden.getId());
			movimiento.setUsuario(usuario);
			movimientoRepository.save(movimiento);
		}

		orden.setEstado(EstadoOrdenCompra.RECIBIDA);
		ordenCompraRepository.save(orden);
		eventoAuditoriaRepository.save(EventoAuditoria.registrar(autenticacion.getName(),
				AccionAuditoria.RECEPCION_COMPRA, ResultadoAuditoria.OK,
				"Orden de compra " + orden.getId()));
		return "redirect:/compras/" + id;
	}

	@GetMapping("/compras.csv")
	public ResponseEntity<byte[]> exportarCsv(Authentication autenticacion) {
		StringBuilder csv = new StringBuilder();
		csv.append(CsvExportador.fila(List.of("orden", "fecha", "proveedor", "estado", "insumo", "cantidad", "costo unitario")));
		int filas = 0;
		for (OrdenCompra orden : ordenCompraRepository.findAllByOrderByFechaDescIdDesc()) {
			for (DetalleOrdenCompra detalle : orden.getDetalles()) {
				csv.append(CsvExportador.fila(List.of(
						String.valueOf(orden.getId()),
						orden.getFecha().toString(),
						orden.getProveedor().getNombre(),
						orden.getEstado().name(),
						detalle.getInsumo().getNombre(),
						dinero.numeroPlano(detalle.getCantidad()),
						dinero.numeroPlano(detalle.getCostoUnitario()))));
				filas++;
			}
		}
		eventoAuditoriaRepository.save(EventoAuditoria.registrar(autenticacion.getName(),
				AccionAuditoria.EXPORTACION_GENERADA, ResultadoAuditoria.OK,
				"Órdenes de compra: " + filas + " filas"));
		String nombre = "compras-" + LocalDate.now(clock) + ".csv";
		return ResponseEntity.ok()
				.header(HttpHeaders.CONTENT_TYPE, "text/csv; charset=UTF-8")
				.header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + nombre + "\"")
				.body(CsvExportador.bytes(csv.toString()));
	}

	private void cargarCatalogos(Model model) {
		model.addAttribute("proveedores", proveedorRepository.findAllByOrderByNombreAsc());
		model.addAttribute("insumos", insumoRepository.buscar(null, null));
	}
}