package com.bakerstock.seguridad;

import java.io.IOException;

import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.stereotype.Component;
import org.thymeleaf.context.WebContext;
import org.thymeleaf.spring6.SpringTemplateEngine;
import org.thymeleaf.web.IWebExchange;
import org.thymeleaf.web.servlet.JakartaServletWebApplication;

import com.bakerstock.dominio.AccionAuditoria;
import com.bakerstock.dominio.EventoAuditoria;
import com.bakerstock.dominio.ResultadoAuditoria;
import com.bakerstock.repositorio.EventoAuditoriaRepository;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

@Component
public class AccesoDenegadoHandler implements AccessDeniedHandler {

	private final EventoAuditoriaRepository eventoAuditoriaRepository;
	private final SpringTemplateEngine plantillas;

	public AccesoDenegadoHandler(EventoAuditoriaRepository eventoAuditoriaRepository,
			SpringTemplateEngine plantillas) {
		this.eventoAuditoriaRepository = eventoAuditoriaRepository;
		this.plantillas = plantillas;
	}

	@Override
	public void handle(HttpServletRequest request, HttpServletResponse response,
			AccessDeniedException exception) throws IOException, ServletException {
		Authentication autenticacion = SecurityContextHolder.getContext().getAuthentication();
		String correo = autenticacion == null ? "anónimo" : autenticacion.getName();
		eventoAuditoriaRepository.save(EventoAuditoria.registrar(correo, AccionAuditoria.ACCESO_DENEGADO,
				ResultadoAuditoria.RECHAZADO, request.getRequestURI()));

		response.setStatus(HttpServletResponse.SC_FORBIDDEN);
		response.setContentType("text/html;charset=UTF-8");
		IWebExchange intercambio = JakartaServletWebApplication.buildApplication(request.getServletContext())
				.buildExchange(request, response);
		WebContext contexto = new WebContext(intercambio, LocaleContextHolder.getLocale());
		plantillas.process("error/403", contexto, response.getWriter());
		response.getWriter().flush();
	}
}
