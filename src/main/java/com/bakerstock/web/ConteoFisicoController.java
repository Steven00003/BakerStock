package com.bakerstock.web;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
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
import com.bakerstock.dominio.ConteoFisico;
import com.bakerstock.dominio.EventoAuditoria;
import com.bakerstock.dominio.Insumo;
import com.bakerstock.dominio.Lote;
import com.bakerstock.dominio.MovimientoInventario;
import com.bakerstock.dominio.ResultadoAuditoria;
import com.bakerstock.dominio.TipoMovimiento;
import com.bakerstock.dominio.Usuario;
import com.bakerstock.repositorio.ConteoFisicoRepository;
import com.bakerstock.repositorio.EventoAuditoriaRepository;
import com.bakerstock.repositorio.InsumoRepository;
import com.bakerstock.repositorio.LoteRepository;
import com.bakerstock.repositorio.MovimientoInventarioRepository;
import com.bakerstock.repositorio.UsuarioRepository;

import org.springframework.context.MessageSource;
import org.springframework.context.i18n.LocaleContextHolder;

import jakarta.validation.Valid;

@Controller
public class ConteoFisicoController {

	private static final Set<String> CAUSAS_VALIDAS = Set.of("MERMA", "ERROR_DE_CONTEO", "DANO", "OTRA");

	private final Clock clock;
	private final ConteoFisicoRepository conteoRepository;
	private final InsumoRepository insumoRepository;
	private final LoteRepository loteRepository;
	private final MovimientoInventarioRepository movimientoRepository;
	private final UsuarioRepository usuarioRepository;
	private final EventoAuditoriaRepository eventoAuditoriaRepository;
	private final MessageSource mensajes;

	public ConteoFisicoController(Clock clock, ConteoFisicoRepository conteoRepository,
			InsumoRepository insumoRepository, LoteRepository loteRepository,
			MovimientoInventarioRepository movimientoRepository, UsuarioRepository usuarioRepository,
			EventoAuditoriaRepository eventoAuditoriaRepository, MessageSource mensajes) {
		this.clock = clock;
		this.conteoRepository = conteoRepository;
		this.insumoRepository = insumoRepository;
		this.loteRepository = loteRepository;
		this.movimientoRepository = movimientoRepository;
		this.usuarioRepository = usuarioRepository;
		this.eventoAuditoriaRepository = eventoAuditoriaRepository;
		this.mensajes = mensajes;
	}

	@GetMapping("/inventario/conteos")
	public String lista(@RequestParam(name = "insumoId", required = false) Long insumoId,
			@RequestParam(name = "desde", required = false) LocalDate desde,
			@RequestParam(name = "hasta", required = false) LocalDate hasta,
			@RequestParam(name = "tipo", required = false) String tipo,
			@RequestParam(name = "page", defaultValue = "0") int pagina,
			@RequestParam(name = "size", defaultValue = "10") int tamano,
			Model model) {
		Page<ConteoFisico> resultado = conteoRepository.buscar(insumoId, desde, hasta,
				tipo == null ? "" : tipo, PageRequest.of(Math.max(pagina, 0), Math.min(Math.max(tamano, 1), 50)));
		model.addAttribute("conteos", resultado);
		model.addAttribute("insumoId", insumoId);
		model.addAttribute("desde", desde);
		model.addAttribute("hasta", hasta);
		model.addAttribute("tipo", tipo);
		model.addAttribute("insumos", insumoRepository.findAllByOrderByNombreAsc());
		return "conteos/lista";
	}

	@GetMapping("/inventario/conteos/{id}")
	public String detalle(@PathVariable("id") Long id, Model model) {
		ConteoFisico conteo = conteoRepository.findWithDetallesById(id)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
		model.addAttribute("conteo", conteo);
		model.addAttribute("movimientos", movimientoRepository
				.findByReferenciaOrderByFechaAscIdAsc("CONTEO:" + id));
		return "conteos/detalle";
	}

	@GetMapping("/inventario/conteos/nuevo")
	public String nuevo(@RequestParam(name = "insumoId", required = false) Long insumoId, Model model) {
		if (!model.containsAttribute("formulario")) {
			ConteoFisicoForm formulario = new ConteoFisicoForm();
			if (insumoId != null) {
				formulario.setInsumoId(insumoId);
			}
			model.addAttribute("formulario", formulario);
		}
		model.addAttribute("insumos", insumoRepository.buscar(null, null).stream()
				.map(i -> insumoRepository.findWithLotesById(i.getId()).orElse(i))
				.toList());
		return "conteos/form";
	}

	@PostMapping("/inventario/conteos/nuevo")
	@Transactional
	public String registrar(@Valid @ModelAttribute("formulario") ConteoFisicoForm formulario,
			BindingResult resultado, Authentication autenticacion, Model model) {
		model.addAttribute("insumos", insumoRepository.buscar(null, null).stream()
				.map(i -> insumoRepository.findWithLotesById(i.getId()).orElse(i))
				.toList());

		if (resultado.hasErrors()) {
			return "conteos/form";
		}

		Insumo insumo = insumoRepository.findWithLotesById(formulario.getInsumoId())
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST));

		LocalDate hoy = LocalDate.now(clock);
		BigDecimal sistema = insumo.stockUtilizable(hoy);
		BigDecimal contada = formulario.getCantidadContada();
		BigDecimal diferencia = contada.subtract(sistema);

		String causa = formulario.getCausa() == null ? "" : formulario.getCausa().trim();
		if ("VENCIMIENTO".equals(causa)) {
			resultado.rejectValue("causa", "validacion.conteo.causa.vencimiento",
					mensajes.getMessage("validacion.conteo.causa.vencimiento", null, LocaleContextHolder.getLocale()));
			return "conteos/form";
		}
		if (diferencia.compareTo(BigDecimal.ZERO) != 0) {
			if (causa.isBlank()) {
				resultado.rejectValue("causa", "validacion.conteo.causa.obligatoria",
						new Object[] { FormatoCantidad.numero(diferencia.abs()), FormatoCantidad.unidad(insumo, diferencia.abs()) },
						mensajes.getMessage("validacion.conteo.causa.obligatoria",
								new Object[] { FormatoCantidad.numero(diferencia.abs()), FormatoCantidad.unidad(insumo, diferencia.abs()) },
								LocaleContextHolder.getLocale()));
				return "conteos/form";
			}
			if (!CAUSAS_VALIDAS.contains(causa)) {
				resultado.rejectValue("causa", "validacion.conteo.causa.invalida",
						new Object[] { causa },
						mensajes.getMessage("validacion.conteo.causa.invalida", new Object[] { causa },
								LocaleContextHolder.getLocale()));
				return "conteos/form";
			}
		}

		String referenciaTemporal = "CONTEO_TEMP:" + UUID.randomUUID();
		if (diferencia.compareTo(BigDecimal.ZERO) < 0) {
			BigDecimal faltante = diferencia.abs();
			BigDecimal restante = faltante;
			BigDecimal saldo = sistema;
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
				movimiento.setTipo(TipoMovimiento.AJUSTE);
				movimiento.setMotivo("CONTEO");
				movimiento.setCantidad(consumir);
				movimiento.setSaldoResultante(saldo);
				movimiento.setFecha(LocalDateTime.now(clock));
				movimiento.setReferencia(referenciaTemporal);
				movimiento.setUsuario(usuarioRepository.findByCorreoIgnoreCase(autenticacion.getName())
						.orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED)));
				movimientoRepository.save(movimiento);

				restante = restante.subtract(consumir);
			}
			if (restante.compareTo(BigDecimal.ZERO) > 0) {
				String mensaje = mensajes.getMessage("validacion.conteo.stock",
						new Object[] { FormatoCantidad.conUnidad(faltante, insumo),
								FormatoCantidad.conUnidad(sistema, insumo),
								FormatoCantidad.conUnidad(restante, insumo) },
						LocaleContextHolder.getLocale());
				resultado.rejectValue("cantidadContada", "STOCK_INSUFICIENTE", mensaje);
				return "conteos/form";
			}
		} else if (diferencia.compareTo(BigDecimal.ZERO) > 0) {
			Lote loteDestino = null;
			for (Lote lote : insumo.getLotes()) {
				if (lote.estaVencido(hoy) || lote.getCantidadActual().compareTo(BigDecimal.ZERO) <= 0) {
					continue;
				}
				if (loteDestino == null || lote.getFechaVencimiento().isAfter(loteDestino.getFechaVencimiento())) {
					loteDestino = lote;
				}
			}
			if (loteDestino == null) {
				String mensaje = mensajes.getMessage("validacion.conteo.sin.lote",
						new Object[] { FormatoCantidad.numero(diferencia), FormatoCantidad.unidad(insumo, diferencia) },
						LocaleContextHolder.getLocale());
				resultado.rejectValue("cantidadContada", "validacion.conteo.sin.lote", mensaje);
				return "conteos/form";
			}
			loteDestino.setCantidadActual(loteDestino.getCantidadActual().add(diferencia));
			loteRepository.save(loteDestino);

			MovimientoInventario movimiento = new MovimientoInventario();
			movimiento.setInsumo(insumo);
			movimiento.setLote(loteDestino);
			movimiento.setTipo(TipoMovimiento.AJUSTE);
			movimiento.setMotivo("CONTEO");
			movimiento.setCantidad(diferencia);
			movimiento.setSaldoResultante(sistema.add(diferencia));
			movimiento.setFecha(LocalDateTime.now(clock));
			movimiento.setReferencia(referenciaTemporal);
			movimiento.setUsuario(usuarioRepository.findByCorreoIgnoreCase(autenticacion.getName())
					.orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED)));
			movimientoRepository.save(movimiento);
		}

		ConteoFisico conteo = new ConteoFisico();
		conteo.setInsumo(insumo);
		conteo.setCantidadSistema(sistema);
		conteo.setCantidadContada(contada);
		conteo.setDiferencia(diferencia);
		conteo.setCausa(causa.isBlank() ? null : causa);
		conteo.setFecha(LocalDate.now(clock));
		conteo.setUsuario(usuarioRepository.findByCorreoIgnoreCase(autenticacion.getName())
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED)));
		conteo = conteoRepository.save(conteo);
		String referenciaFinal = "CONTEO:" + conteo.getId();
		for (MovimientoInventario movimiento : movimientoRepository.findByReferenciaOrderByFechaAscIdAsc(referenciaTemporal)) {
			movimiento.setReferencia(referenciaFinal);
			movimientoRepository.save(movimiento);
		}

		eventoAuditoriaRepository.save(EventoAuditoria.registrar(autenticacion.getName(),
				AccionAuditoria.CONTEO_FISICO_REGISTRADO, ResultadoAuditoria.OK,
				insumo.getNombre() + " diferencia " + diferencia.stripTrailingZeros().toPlainString()));
		return "redirect:/inventario/conteos?registrado";
	}
}