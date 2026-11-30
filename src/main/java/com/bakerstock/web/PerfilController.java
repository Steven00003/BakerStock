package com.bakerstock.web;

import org.springframework.security.core.Authentication;
import java.time.Clock;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;

import com.bakerstock.dominio.AccionAuditoria;
import com.bakerstock.dominio.EventoAuditoria;
import com.bakerstock.dominio.ResultadoAuditoria;
import com.bakerstock.dominio.Usuario;
import com.bakerstock.repositorio.EventoAuditoriaRepository;
import com.bakerstock.repositorio.UsuarioRepository;

import org.springframework.context.MessageSource;
import org.springframework.context.i18n.LocaleContextHolder;

import jakarta.validation.Valid;

@Controller
public class PerfilController {

	private final Clock clock;
	private final UsuarioRepository usuarioRepository;
	private final EventoAuditoriaRepository eventoAuditoriaRepository;
	private final PasswordEncoder passwordEncoder;
	private final MessageSource mensajes;

	public PerfilController(Clock clock, UsuarioRepository usuarioRepository,
			EventoAuditoriaRepository eventoAuditoriaRepository,
			PasswordEncoder passwordEncoder, MessageSource mensajes) {
		this.clock = clock;
		this.usuarioRepository = usuarioRepository;
		this.eventoAuditoriaRepository = eventoAuditoriaRepository;
		this.passwordEncoder = passwordEncoder;
		this.mensajes = mensajes;
	}

	@GetMapping("/perfil")
	public String perfil(Authentication autenticacion, Model model) {
		Usuario usuario = usuarioRepository.findByCorreoIgnoreCase(autenticacion.getName()).orElseThrow();
		model.addAttribute("usuario", usuario);
		return "perfil/detalle";
	}

	@GetMapping("/perfil/contrasena")
	public String formulario(Authentication autenticacion, Model model) {
		if (!model.containsAttribute("formulario")) {
			model.addAttribute("formulario", new CambioContrasenaForm());
		}
		Usuario usuario = usuarioRepository.findByCorreoIgnoreCase(autenticacion.getName()).orElseThrow();
		model.addAttribute("usuario", usuario);
		return "perfil/contrasena";
	}

	@PostMapping("/perfil/contrasena")
	public String cambiar(Authentication autenticacion,
			@Valid @ModelAttribute("formulario") CambioContrasenaForm formulario,
			BindingResult resultado, Model model) {
		Usuario usuario = usuarioRepository.findByCorreoIgnoreCase(autenticacion.getName()).orElseThrow();
		model.addAttribute("usuario", usuario);

		if (resultado.hasErrors()) {
			return "perfil/contrasena";
		}
		if (!passwordEncoder.matches(formulario.getActual(), usuario.getContrasenaHash())) {
			resultado.rejectValue("actual", "validacion.contrasena.actual.incorrecta", null,
					mensajes.getMessage("validacion.contrasena.actual.incorrecta", null, LocaleContextHolder.getLocale()));
			return "perfil/contrasena";
		}
		if (formulario.getNueva().equals(formulario.getActual())) {
			resultado.rejectValue("nueva", "validacion.contrasena.nueva.igual", null,
					mensajes.getMessage("validacion.contrasena.nueva.igual", null, LocaleContextHolder.getLocale()));
			return "perfil/contrasena";
		}
		if (!formulario.getNueva().equals(formulario.getConfirmacion())) {
			resultado.rejectValue("confirmacion", "validacion.contrasena.confirmacion.noCoincide", null,
					mensajes.getMessage("validacion.contrasena.confirmacion.noCoincide", null, LocaleContextHolder.getLocale()));
			return "perfil/contrasena";
		}

		usuario.setContrasenaHash(passwordEncoder.encode(formulario.getNueva()));
		usuario.setDebeCambiarContrasena(false);
		usuario.setActualizadoEn(java.time.LocalDateTime.now(clock));
		usuarioRepository.save(usuario);

		eventoAuditoriaRepository.save(EventoAuditoria.registrar(autenticacion.getName(),
				AccionAuditoria.CONTRASENA_CAMBIADA, ResultadoAuditoria.OK, "Contraseña cambiada"));
		return "redirect:/perfil?cambiada";
	}
}