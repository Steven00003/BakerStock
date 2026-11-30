package com.bakerstock.web;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.MessageSource;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;

import com.bakerstock.dominio.AccionAuditoria;
import com.bakerstock.dominio.Categoria;
import com.bakerstock.dominio.EventoAuditoria;
import com.bakerstock.dominio.Insumo;
import com.bakerstock.dominio.Lote;
import com.bakerstock.dominio.MovimientoInventario;
import com.bakerstock.dominio.ResultadoAuditoria;
import com.bakerstock.dominio.TipoMovimiento;
import com.bakerstock.dominio.UnidadBase;
import com.bakerstock.repositorio.EventoAuditoriaRepository;
import com.bakerstock.repositorio.InsumoRepository;
import com.bakerstock.repositorio.MovimientoInventarioRepository;

import jakarta.validation.Valid;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Controller
public class InsumoController {

	private final Clock clock;
	private final InsumoRepository insumoRepository;
	private final MovimientoInventarioRepository movimientoRepository;
	private final EventoAuditoriaRepository eventoAuditoriaRepository;
	private final MessageSource mensajes;
	private final Dinero dinero;
	private final int diasCritico;
	private final int diasAlerta;

	public InsumoController(Clock clock, InsumoRepository insumoRepository,
			MovimientoInventarioRepository movimientoRepository,
			EventoAuditoriaRepository eventoAuditoriaRepository,
			MessageSource mensajes, Dinero dinero,
			@Value("${bakerstock.cobertura.dias-critico:7}") int diasCritico,
			@Value("${bakerstock.cobertura.dias-alerta:14}") int diasAlerta) {
		this.clock = clock;
		this.insumoRepository = insumoRepository;
		this.movimientoRepository = movimientoRepository;
		this.eventoAuditoriaRepository = eventoAuditoriaRepository;
		this.mensajes = mensajes;
		this.dinero = dinero;
		this.diasCritico = diasCritico;
		this.diasAlerta = diasAlerta;
	}

	@GetMapping("/insumos/nuevo")
	public String nuevo(Model model) {
		model.addAttribute("formulario", new InsumoForm());
		return "insumos/form";
	}

	@GetMapping("/insumos")
	public String lista(@RequestParam(name = "q", required = false) String texto,
			@RequestParam(name = "categoria", required = false) String categoria, Model model) {
		Categoria filtro = null;
		if (categoria != null && !categoria.isBlank()) {
			try {
				filtro = Categoria.valueOf(categoria);
			} catch (IllegalArgumentException e) {
				filtro = null;
			}
		}
		String patron = (texto != null && !texto.isBlank()) ? texto.trim() : null;
		List<Insumo> resultados = insumoRepository.buscar(patron, filtro);
		model.addAttribute("insumos", resultados);
		model.addAttribute("categorias", Categoria.values());
		model.addAttribute("q", patron != null ? patron : "");
		model.addAttribute("categoria", filtro != null ? filtro.name() : "");
		model.addAttribute("coberturas", CoberturaStock.calcular(
				resultados, movimientoRepository, LocalDate.now(clock), diasCritico, diasAlerta));
		return "insumos/lista";
	}

	@GetMapping("/insumos/{id}")
	public String detalle(@PathVariable("id") Long id, Model model) {
		Insumo insumo = insumoRepository.findWithLotesById(id)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
		BigDecimal cantidadLotesVencidos = insumo.getLotes().stream()
				.filter(lote -> lote.estaVencido(LocalDate.now(clock)) && lote.getCantidadActual().compareTo(BigDecimal.ZERO) > 0)
				.map(Lote::getCantidadActual)
				.reduce(BigDecimal.ZERO, BigDecimal::add);
		model.addAttribute("insumo", insumo);
		model.addAttribute("hoy", LocalDate.now(clock));
		model.addAttribute("cantidadLotesVencidos", cantidadLotesVencidos);
		model.addAttribute("coberturas", CoberturaStock.calcular(
				List.of(insumo), movimientoRepository, LocalDate.now(clock), diasCritico, diasAlerta));
		return "insumos/detalle";
	}

	@GetMapping("/insumos/{id}/kardex")
	public String kardex(@PathVariable("id") Long id,
			@RequestParam(name = "desde", required = false) LocalDate desde,
			@RequestParam(name = "hasta", required = false) LocalDate hasta,
			@RequestParam(name = "tipo", required = false) String tipo,
			Model model) {
		Insumo insumo = insumoRepository.findWithLotesById(id)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
		TipoMovimiento tipoFiltro = null;
		if (tipo != null && !tipo.isBlank()) {
			try {
				tipoFiltro = TipoMovimiento.valueOf(tipo);
			} catch (IllegalArgumentException e) {
				tipoFiltro = null;
			}
		}
		final TipoMovimiento filtroTipo = tipoFiltro;
		List<MovimientoInventario> movimientos = movimientoRepository.findByInsumoOrderByFechaAscIdAsc(insumo).stream()
				.filter(m -> desde == null || !m.getFecha().toLocalDate().isBefore(desde))
				.filter(m -> hasta == null || !m.getFecha().toLocalDate().isAfter(hasta))
				.filter(m -> filtroTipo == null || m.getTipo() == filtroTipo)
				.collect(Collectors.toList());

		BigDecimal totalEntradas = movimientos.stream()
				.filter(m -> m.getTipo() == TipoMovimiento.ENTRADA)
				.map(MovimientoInventario::getCantidad)
				.reduce(BigDecimal.ZERO, BigDecimal::add);
		BigDecimal totalSalidas = movimientos.stream()
				.filter(m -> m.getTipo() == TipoMovimiento.SALIDA)
				.map(MovimientoInventario::getCantidad)
				.reduce(BigDecimal.ZERO, BigDecimal::add);

		model.addAttribute("insumo", insumo);
		model.addAttribute("movimientos", movimientos);
		model.addAttribute("totalEntradas", totalEntradas);
		model.addAttribute("totalSalidas", totalSalidas);
		model.addAttribute("desde", desde);
		model.addAttribute("hasta", hasta);
		model.addAttribute("tipo", tipoFiltro != null ? tipoFiltro.name() : "");
		model.addAttribute("hoy", LocalDate.now(clock));
		return "insumos/kardex";
	}

	@GetMapping("/insumos/{id}/kardex.csv")
	public ResponseEntity<byte[]> exportarKardexCsv(@PathVariable("id") Long id,
			@RequestParam(name = "desde", required = false) LocalDate desde,
			@RequestParam(name = "hasta", required = false) LocalDate hasta,
			@RequestParam(name = "tipo", required = false) String tipo,
			Authentication autenticacion) {
		Insumo insumo = insumoRepository.findWithLotesById(id)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
		TipoMovimiento tipoFiltro = null;
		if (tipo != null && !tipo.isBlank()) {
			try {
				tipoFiltro = TipoMovimiento.valueOf(tipo);
			} catch (IllegalArgumentException e) {
				tipoFiltro = null;
			}
		}
		final TipoMovimiento filtroTipo = tipoFiltro;
		List<MovimientoInventario> movimientos = movimientoRepository.findByInsumoOrderByFechaAscIdAsc(insumo).stream()
				.filter(m -> desde == null || !m.getFecha().toLocalDate().isBefore(desde))
				.filter(m -> hasta == null || !m.getFecha().toLocalDate().isAfter(hasta))
				.filter(m -> filtroTipo == null || m.getTipo() == filtroTipo)
				.toList();

		StringBuilder csv = new StringBuilder();
		csv.append(CsvExportador.fila(List.of("fecha", "tipo", "motivo", "lote", "cantidad", "saldo resultante", "usuario")));
		for (MovimientoInventario movimiento : movimientos) {
			csv.append(CsvExportador.fila(List.of(
					movimiento.getFecha().toLocalDate().toString(),
					movimiento.getTipo().name(),
					movimiento.getMotivo(),
					movimiento.getLote() != null ? movimiento.getLote().getNumeroLote() : "-",
					dinero.numeroPlano(movimiento.getCantidad()),
					dinero.numeroPlano(movimiento.getSaldoResultante()),
					movimiento.getUsuario().getCorreo())));
		}
		eventoAuditoriaRepository.save(EventoAuditoria.registrar(autenticacion.getName(),
				AccionAuditoria.EXPORTACION_GENERADA, ResultadoAuditoria.OK,
				"Kardex " + insumo.getNombre() + ": " + movimientos.size() + " filas"));
		String nombre = "kardex-" + insumo.getNombre().toLowerCase().replaceAll("[^a-z0-9]+", "-") + "-"
				+ LocalDate.now(clock) + ".csv";
		return ResponseEntity.ok()
				.header(HttpHeaders.CONTENT_TYPE, "text/csv; charset=UTF-8")
				.header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + nombre + "\"")
				.body(CsvExportador.bytes(csv.toString()));
	}

	@PostMapping("/insumos/nuevo")
	@Transactional
	public String registrar(@Valid @ModelAttribute("formulario") InsumoForm formulario,
			BindingResult resultado, Authentication autenticacion, Model model) {
		if (resultado.hasErrors()) {
			return "insumos/form";
		}
		if (formulario.getStockMinimo() != null && formulario.getStockMinimo().signum() < 0) {
			resultado.rejectValue("stockMinimo", "validacion.insumo.stock.negativo",
					new Object[] { FormatoCantidad.numero(formulario.getStockMinimo()) },
					mensajes.getMessage("validacion.insumo.stock.negativo",
							new Object[] { FormatoCantidad.numero(formulario.getStockMinimo()) },
							LocaleContextHolder.getLocale()));
			return "insumos/form";
		}
		if (insumoRepository.existsByNombreIgnoreCase(formulario.getNombre())) {
			resultado.rejectValue("nombre", "validacion.insumo.nombre.duplicado",
					new Object[] { formulario.getNombre().trim() },
					mensajes.getMessage("validacion.insumo.nombre.duplicado",
							new Object[] { formulario.getNombre().trim() },
							LocaleContextHolder.getLocale()));
			return "insumos/form";
		}
		Insumo insumo = new Insumo();
		insumo.setNombre(formulario.getNombre().trim());
		insumo.setUnidadBase(UnidadBase.valueOf(formulario.getUnidadBase()));
		insumo.setCategoria(Categoria.valueOf(formulario.getCategoria()));
		insumo.setStockMinimo(formulario.getStockMinimo());
		insumo.setActivo(true);
		insumoRepository.save(insumo);
		eventoAuditoriaRepository.save(EventoAuditoria.registrar(autenticacion.getName(),
				AccionAuditoria.INSUMO_CREADO, ResultadoAuditoria.OK, insumo.getNombre()));
		return "redirect:/insumos/nuevo?creado";
	}

	/**
	 * Formulario de edición (función ampliada del Sprint 1). El Administrador
	 * también edita, igual que al crear.
	 */
	@GetMapping("/insumos/{id}/editar")
	public String editar(@PathVariable("id") Long id, Model model) {
		Insumo insumo = insumoRepository.findById(id)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
		InsumoForm formulario = new InsumoForm();
		formulario.setNombre(insumo.getNombre());
		formulario.setUnidadBase(insumo.getUnidadBase().name());
		formulario.setCategoria(insumo.getCategoria().name());
		formulario.setStockMinimo(insumo.getStockMinimo());
		model.addAttribute("formulario", formulario);
		model.addAttribute("edicion", true);
		model.addAttribute("insumoId", insumo.getId());
		return "insumos/form";
	}

	/**
	 * Guarda la edición: validaciones de formulario, nombre único sin
	 * distinguir mayúsculas (excepto el propio insumo) y evento de auditoría.
	 * Nunca crea lotes: el stock solo cambia con recepciones, ajustes y ventas.
	 */
	@PostMapping("/insumos/{id}/editar")
	@Transactional
	public String guardarEdicion(@PathVariable("id") Long id,
			@Valid @ModelAttribute("formulario") InsumoForm formulario,
			BindingResult resultado, Authentication autenticacion, Model model) {
		model.addAttribute("edicion", true);
		model.addAttribute("insumoId", id);
		Insumo insumo = insumoRepository.findById(id)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
		if (resultado.hasErrors()) {
			return "insumos/form";
		}
		if (formulario.getStockMinimo() != null && formulario.getStockMinimo().signum() < 0) {
			resultado.rejectValue("stockMinimo", "validacion.insumo.stock.negativo",
					new Object[] { FormatoCantidad.numero(formulario.getStockMinimo()) },
					mensajes.getMessage("validacion.insumo.stock.negativo",
							new Object[] { FormatoCantidad.numero(formulario.getStockMinimo()) },
							LocaleContextHolder.getLocale()));
			return "insumos/form";
		}
		insumoRepository.findByNombreIgnoreCase(formulario.getNombre().trim())
				.filter(otro -> !otro.getId().equals(id))
				.ifPresent(otro -> resultado.rejectValue("nombre", "validacion.insumo.nombre.duplicado",
						new Object[] { formulario.getNombre().trim() },
						mensajes.getMessage("validacion.insumo.nombre.duplicado",
								new Object[] { formulario.getNombre().trim() },
								LocaleContextHolder.getLocale())));
		if (resultado.hasErrors()) {
			return "insumos/form";
		}
		insumo.setNombre(formulario.getNombre().trim());
		insumo.setUnidadBase(UnidadBase.valueOf(formulario.getUnidadBase()));
		insumo.setCategoria(Categoria.valueOf(formulario.getCategoria()));
		insumo.setStockMinimo(formulario.getStockMinimo());
		insumoRepository.save(insumo);
		eventoAuditoriaRepository.save(EventoAuditoria.registrar(autenticacion.getName(),
				AccionAuditoria.INSUMO_EDITADO, ResultadoAuditoria.OK, insumo.getNombre()));
		return "redirect:/insumos/" + id;
	}

}
