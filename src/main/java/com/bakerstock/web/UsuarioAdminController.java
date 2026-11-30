package com.bakerstock.web;

import java.security.SecureRandom;
import java.util.List;
import java.time.Clock;
import java.util.Objects;
import java.util.stream.Collectors;

import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.bakerstock.dominio.AccionAuditoria;
import com.bakerstock.dominio.EventoAuditoria;
import com.bakerstock.dominio.ResultadoAuditoria;
import com.bakerstock.dominio.Rol;
import com.bakerstock.dominio.Usuario;
import com.bakerstock.repositorio.EventoAuditoriaRepository;
import com.bakerstock.repositorio.UsuarioRepository;

import org.springframework.context.MessageSource;
import org.springframework.context.i18n.LocaleContextHolder;

import jakarta.validation.Valid;

@Controller
public class UsuarioAdminController {

	private static final String CARACTERES = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnpqrstuvwxyz23456789";
	private static final SecureRandom ALEATORIO = new SecureRandom();

	private final Clock clock;
	private final UsuarioRepository usuarioRepository;
	private final EventoAuditoriaRepository eventoAuditoriaRepository;
	private final PasswordEncoder passwordEncoder;
	private final MessageSource mensajes;

	public UsuarioAdminController(Clock clock, UsuarioRepository usuarioRepository,
			EventoAuditoriaRepository eventoAuditoriaRepository,
			PasswordEncoder passwordEncoder, MessageSource mensajes) {
		this.clock = clock;
		this.usuarioRepository = usuarioRepository;
		this.eventoAuditoriaRepository = eventoAuditoriaRepository;
		this.passwordEncoder = passwordEncoder;
		this.mensajes = mensajes;
	}

	@GetMapping("/admin/usuarios")
	public String lista(@RequestParam(name = "rol", required = false) String rolTexto,
			@RequestParam(name = "estado", required = false) String estado,
			@RequestParam(name = "q", required = false) String texto, Model model) {
		List<Usuario> usuarios = usuarioRepository.findAll();
		if (rolTexto != null && !rolTexto.isBlank()) {
			try {
				Rol rol = Rol.valueOf(rolTexto);
				usuarios = usuarios.stream().filter(u -> u.getRol() == rol).collect(Collectors.toList());
			} catch (IllegalArgumentException e) {
				// Se ignora un filtro inválido.
			}
		}
		if (estado != null && !estado.isBlank()) {
			boolean activo = "activo".equalsIgnoreCase(estado);
			usuarios = usuarios.stream().filter(u -> u.isActivo() == activo).collect(Collectors.toList());
		}
		if (texto != null && !texto.isBlank()) {
			String patron = texto.trim().toLowerCase();
			usuarios = usuarios.stream()
					.filter(u -> u.getNombre().toLowerCase().contains(patron)
							|| u.getCorreo().toLowerCase().contains(patron))
					.collect(Collectors.toList());
		}
		model.addAttribute("usuarios", usuarios);
		model.addAttribute("roles", Rol.values());
		model.addAttribute("rolFiltro", rolTexto == null ? "" : rolTexto);
		model.addAttribute("estadoFiltro", estado == null ? "" : estado);
		model.addAttribute("q", texto == null ? "" : texto);
		return "admin/usuarios/lista";
	}

	@GetMapping("/admin/usuarios/nuevo")
	public String nuevo(Model model) {
		model.addAttribute("formulario", new UsuarioForm());
		model.addAttribute("roles", Rol.values());
		return "admin/usuarios/form";
	}

	@PostMapping("/admin/usuarios/nuevo")
	public String crear(@Valid @ModelAttribute("formulario") UsuarioForm formulario,
			BindingResult resultado, Authentication autenticacion, Model model,
			RedirectAttributes redirectAttributes) {
		if (resultado.hasErrors()) {
			model.addAttribute("roles", Rol.values());
			return "admin/usuarios/form";
		}
		if (usuarioRepository.findByCorreoIgnoreCase(formulario.getCorreo()).isPresent()) {
			resultado.rejectValue("correo", "validacion.usuario.correo.duplicado",
					new Object[] { formulario.getCorreo() },
					mensajes.getMessage("validacion.usuario.correo.duplicado",
							new Object[] { formulario.getCorreo() },
							LocaleContextHolder.getLocale()));
			model.addAttribute("roles", Rol.values());
			return "admin/usuarios/form";
		}

		String contrasenaTemporal = generarContrasenaTemporal();
		Usuario usuario = new Usuario();
		usuario.setNombre(formulario.getNombre().trim());
		usuario.setCorreo(formulario.getCorreo());
		usuario.setContrasenaHash(passwordEncoder.encode(contrasenaTemporal));
		usuario.setRol(formulario.getRol());
		usuario.setActivo(true);
		usuario.setDebeCambiarContrasena(true);
		usuarioRepository.save(usuario);

		eventoAuditoriaRepository.save(EventoAuditoria.registrar(autenticacion.getName(),
				AccionAuditoria.USUARIO_CREADO, ResultadoAuditoria.OK, usuario.getCorreo()));

		redirectAttributes.addFlashAttribute("contrasenaTemporal", contrasenaTemporal);
		redirectAttributes.addFlashAttribute("usuarioTemporal", usuario.getCorreo());
		return "redirect:/admin/usuarios";
	}

	@GetMapping("/admin/usuarios/{id}/editar")
	public String editar(@PathVariable Long id, Model model) {
		Usuario usuario = usuarioRepository.findById(id)
				.orElseThrow(() -> new ResponseStatusException(org.springframework.http.HttpStatus.NOT_FOUND));
		UsuarioEdicionForm formulario = new UsuarioEdicionForm();
		formulario.setNombre(usuario.getNombre());
		formulario.setRol(usuario.getRol());
		model.addAttribute("formulario", formulario);
		model.addAttribute("usuario", usuario);
		model.addAttribute("roles", Rol.values());
		model.addAttribute("edicion", true);
		return "admin/usuarios/form";
	}

	@PostMapping("/admin/usuarios/{id}/editar")
	public String guardarEdicion(@PathVariable Long id,
			@Valid @ModelAttribute("formulario") UsuarioEdicionForm formulario,
			BindingResult resultado, Authentication autenticacion, Model model) {
		Usuario objetivo = usuarioRepository.findById(id)
				.orElseThrow(() -> new ResponseStatusException(org.springframework.http.HttpStatus.NOT_FOUND));
		Usuario actual = usuarioRepository.findByCorreoIgnoreCase(autenticacion.getName()).orElseThrow();

		model.addAttribute("usuario", objetivo);
		model.addAttribute("roles", Rol.values());
		model.addAttribute("edicion", true);

		if (resultado.hasErrors()) {
			return "admin/usuarios/form";
		}

		if (Objects.equals(actual.getId(), id) && formulario.getRol() != Rol.ADMINISTRADOR) {
			resultado.rejectValue("rol", "validacion.usuario.rol.propio", null,
					mensajes.getMessage("validacion.usuario.rol.propio", null, LocaleContextHolder.getLocale()));
			return "admin/usuarios/form";
		}
		if (objetivo.getRol() == Rol.ADMINISTRADOR && formulario.getRol() != Rol.ADMINISTRADOR
				&& administradoresActivos() <= 1 && objetivo.isActivo()) {
			resultado.rejectValue("rol", "validacion.usuario.ultimo.admin", null,
					mensajes.getMessage("validacion.usuario.ultimo.admin", null, LocaleContextHolder.getLocale()));
			return "admin/usuarios/form";
		}

		String rolAnterior = objetivo.getRol().name();
		objetivo.setNombre(formulario.getNombre().trim());
		objetivo.setRol(formulario.getRol());
		objetivo.setActualizadoEn(java.time.LocalDateTime.now(clock));
		usuarioRepository.save(objetivo);

		eventoAuditoriaRepository.save(EventoAuditoria.registrar(autenticacion.getName(),
				AccionAuditoria.USUARIO_EDITADO, ResultadoAuditoria.OK,
				objetivo.getCorreo() + ": " + rolAnterior + " -> " + objetivo.getRol().name()));
		return "redirect:/admin/usuarios";
	}

	@PostMapping("/admin/usuarios/{id}/estado")
	public String cambiarEstado(@PathVariable Long id,
			@RequestParam(name = "activo", required = false) Boolean activo,
			@RequestParam(name = "accion", required = false) String accion,
			Authentication autenticacion) {
		boolean nuevoEstado;
		if (activo != null) {
			nuevoEstado = activo;
		} else if ("activar".equalsIgnoreCase(accion)) {
			nuevoEstado = true;
		} else if ("desactivar".equalsIgnoreCase(accion)) {
			nuevoEstado = false;
		} else {
			return "redirect:/admin/usuarios?error=accion";
		}
		return cambiarEstado(id, nuevoEstado, autenticacion);
	}

	@PostMapping("/admin/usuarios/{id}/desactivar")
	public String desactivar(@PathVariable Long id, Authentication autenticacion) {
		return cambiarEstado(id, false, autenticacion);
	}

	@PostMapping("/admin/usuarios/{id}/activar")
	public String activar(@PathVariable Long id, Authentication autenticacion) {
		return cambiarEstado(id, true, autenticacion);
	}

	private String cambiarEstado(Long id, boolean nuevoEstado, Authentication autenticacion) {
		Usuario actual = usuarioRepository.findByCorreoIgnoreCase(autenticacion.getName()).orElseThrow();
		Usuario objetivo = usuarioRepository.findById(id).orElseThrow();

		if (Objects.equals(actual.getId(), id) && !nuevoEstado) {
			eventoAuditoriaRepository.save(EventoAuditoria.registrar(autenticacion.getName(),
					AccionAuditoria.USUARIO_DESACTIVADO, ResultadoAuditoria.RECHAZADO,
					"No se puede desactivar la propia cuenta"));
			return "redirect:/admin/usuarios?error=propia";
		}
		if (objetivo.getRol() == Rol.ADMINISTRADOR && !nuevoEstado && administradoresActivos() <= 1) {
			eventoAuditoriaRepository.save(EventoAuditoria.registrar(autenticacion.getName(),
					AccionAuditoria.USUARIO_DESACTIVADO, ResultadoAuditoria.RECHAZADO,
					"Debe quedar al menos un Administrador activo"));
			return "redirect:/admin/usuarios?error=ultimo-administrador";
		}

		objetivo.setActivo(nuevoEstado);
		objetivo.setActualizadoEn(java.time.LocalDateTime.now(clock));
		usuarioRepository.save(objetivo);

		AccionAuditoria accion = nuevoEstado ? AccionAuditoria.USUARIO_ACTIVADO : AccionAuditoria.USUARIO_DESACTIVADO;
		eventoAuditoriaRepository.save(EventoAuditoria.registrar(autenticacion.getName(),
				accion, ResultadoAuditoria.OK, objetivo.getCorreo()));
		return "redirect:/admin/usuarios";
	}

	private long administradoresActivos() {
		return usuarioRepository.findAll().stream()
				.filter(u -> u.isActivo() && u.getRol() == Rol.ADMINISTRADOR)
				.count();
	}

	private String generarContrasenaTemporal() {
		StringBuilder builder = new StringBuilder(12);
		boolean tieneLetra = false;
		boolean tieneNumero = false;
		while (builder.length() < 12 || !tieneLetra || !tieneNumero) {
			builder.setLength(0);
			tieneLetra = false;
			tieneNumero = false;
			for (int i = 0; i < 12; i++) {
				char c = CARACTERES.charAt(ALEATORIO.nextInt(CARACTERES.length()));
				builder.append(c);
				if (Character.isLetter(c)) {
					tieneLetra = true;
				}
				if (Character.isDigit(c)) {
					tieneNumero = true;
				}
			}
		}
		return builder.toString();
	}

}
