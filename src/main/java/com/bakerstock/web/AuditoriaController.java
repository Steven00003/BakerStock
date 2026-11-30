package com.bakerstock.web;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Arrays;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

import com.bakerstock.dominio.AccionAuditoria;
import com.bakerstock.dominio.EventoAuditoria;
import com.bakerstock.repositorio.EventoAuditoriaRepository;

import org.springframework.context.MessageSource;
import org.springframework.context.i18n.LocaleContextHolder;

@Controller
public class AuditoriaController {

	private static final int TAMANO_PAGINA = 25;

	private final EventoAuditoriaRepository eventoAuditoriaRepository;
	private final MessageSource mensajes;

	public AuditoriaController(EventoAuditoriaRepository eventoAuditoriaRepository, MessageSource mensajes) {
		this.eventoAuditoriaRepository = eventoAuditoriaRepository;
		this.mensajes = mensajes;
	}

	@GetMapping("/auditoria")
	public String lista(@RequestParam(name = "usuario", required = false) String usuario,
			@RequestParam(name = "accion", required = false) String accionTexto,
			@RequestParam(name = "desde", required = false) LocalDate desde,
			@RequestParam(name = "hasta", required = false) LocalDate hasta,
			@RequestParam(name = "page", required = false, defaultValue = "0") int pagina,
			Authentication autenticacion, Model model) {
		AccionAuditoria accion = null;
		if (accionTexto != null && !accionTexto.isBlank()) {
			try {
				accion = AccionAuditoria.valueOf(accionTexto);
			} catch (IllegalArgumentException e) {
				accion = null;
			}
		}

		if (desde != null && hasta != null && desde.isAfter(hasta)) {
			model.addAttribute("error", mensajes.getMessage("validacion.auditoria.rango", null, LocaleContextHolder.getLocale()));
			model.addAttribute("usuario", usuario == null ? "" : usuario);
			model.addAttribute("accion", accionTexto == null ? "" : accionTexto);
			model.addAttribute("desde", desde);
			model.addAttribute("hasta", hasta);
			model.addAttribute("acciones", AccionAuditoria.values());
			model.addAttribute("eventos", org.springframework.data.domain.Page.empty());
			return "auditoria/lista";
		}

		LocalDateTime desdeFecha = desde == null ? null : desde.atStartOfDay();
		LocalDateTime hastaFecha = hasta == null ? null : hasta.atTime(23, 59, 59, 999999999);

		Pageable pageable = PageRequest.of(Math.max(pagina, 0), TAMANO_PAGINA);
		Page<EventoAuditoria> eventos = eventoAuditoriaRepository.buscar(
				usuario == null || usuario.isBlank() ? null : usuario.trim(),
				accion, desdeFecha, hastaFecha, pageable);

		model.addAttribute("eventos", eventos);
		model.addAttribute("usuario", usuario == null ? "" : usuario);
		model.addAttribute("accion", accionTexto == null ? "" : accionTexto);
		model.addAttribute("desde", desde);
		model.addAttribute("hasta", hasta);
		model.addAttribute("acciones", Arrays.asList(AccionAuditoria.values()));
		return "auditoria/lista";
	}
}