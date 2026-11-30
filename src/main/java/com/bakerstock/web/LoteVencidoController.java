package com.bakerstock.web;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.server.ResponseStatusException;

import com.bakerstock.dominio.AccionAuditoria;
import com.bakerstock.dominio.EventoAuditoria;
import com.bakerstock.dominio.Insumo;
import com.bakerstock.dominio.Lote;
import com.bakerstock.dominio.MovimientoInventario;
import com.bakerstock.dominio.ResultadoAuditoria;
import com.bakerstock.dominio.TipoMovimiento;
import com.bakerstock.dominio.Usuario;
import com.bakerstock.repositorio.EventoAuditoriaRepository;
import com.bakerstock.repositorio.InsumoRepository;
import com.bakerstock.repositorio.LoteRepository;
import com.bakerstock.repositorio.MovimientoInventarioRepository;
import com.bakerstock.repositorio.UsuarioRepository;

import org.springframework.context.MessageSource;
import org.springframework.context.i18n.LocaleContextHolder;

@Controller
public class LoteVencidoController {

	private final Clock clock;
	private final LoteRepository loteRepository;
	private final InsumoRepository insumoRepository;
	private final MovimientoInventarioRepository movimientoRepository;
	private final UsuarioRepository usuarioRepository;
	private final EventoAuditoriaRepository eventoAuditoriaRepository;
	private final MessageSource mensajes;

	public LoteVencidoController(Clock clock, LoteRepository loteRepository, InsumoRepository insumoRepository,
			MovimientoInventarioRepository movimientoRepository, UsuarioRepository usuarioRepository,
			EventoAuditoriaRepository eventoAuditoriaRepository, MessageSource mensajes) {
		this.clock = clock;
		this.loteRepository = loteRepository;
		this.insumoRepository = insumoRepository;
		this.movimientoRepository = movimientoRepository;
		this.usuarioRepository = usuarioRepository;
		this.eventoAuditoriaRepository = eventoAuditoriaRepository;
		this.mensajes = mensajes;
	}

	@GetMapping("/lotes/vencidos")
	public String lista(Model model) {
		model.addAttribute("lotes", loteRepository.findByCantidadActualGreaterThanAndFechaVencimientoBefore(
				BigDecimal.ZERO, LocalDate.now(clock)));
		return "lotes/vencidos";
	}

	@PostMapping("/lotes/{id}/retiro")
	@Transactional
	public String retirar(@PathVariable("id") Long id, Authentication autenticacion, Model model) {
		Lote lote = loteRepository.findById(id)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
		LocalDate hoy = LocalDate.now(clock);

		if (!lote.estaVencido(hoy) || lote.getCantidadActual().compareTo(BigDecimal.ZERO) <= 0) {
			model.addAttribute("lotes", loteRepository.findByCantidadActualGreaterThanAndFechaVencimientoBefore(
					BigDecimal.ZERO, hoy));
			model.addAttribute("error", mensajes.getMessage("validacion.lote.retiro", null, LocaleContextHolder.getLocale()));
			return "lotes/vencidos";
		}

		Insumo insumo = insumoRepository.findWithLotesById(lote.getInsumo().getId())
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
		BigDecimal cantidad = lote.getCantidadActual();
		BigDecimal saldo = insumo.stockTotal().subtract(cantidad);

		lote.setCantidadActual(BigDecimal.ZERO);
		loteRepository.save(lote);

		Usuario usuario = usuarioRepository.findByCorreoIgnoreCase(autenticacion.getName())
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));

		MovimientoInventario movimiento = new MovimientoInventario();
		movimiento.setInsumo(insumo);
		movimiento.setLote(lote);
		movimiento.setTipo(TipoMovimiento.AJUSTE);
		movimiento.setMotivo("RETIRO");
		movimiento.setCantidad(cantidad);
		movimiento.setSaldoResultante(saldo);
		movimiento.setFecha(LocalDateTime.now(clock));
		movimiento.setReferencia("CAUSA:VENCIMIENTO");
		movimiento.setUsuario(usuario);
		movimientoRepository.save(movimiento);

		eventoAuditoriaRepository.save(EventoAuditoria.registrar(autenticacion.getName(),
				AccionAuditoria.RETIRO_VENCIMIENTO, ResultadoAuditoria.OK,
				lote.getNumeroLote() + " - " + insumo.getNombre()));
		return "redirect:/lotes/vencidos?retirado";
	}
}