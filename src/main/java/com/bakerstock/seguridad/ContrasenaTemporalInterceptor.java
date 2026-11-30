package com.bakerstock.seguridad;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import com.bakerstock.dominio.Usuario;
import com.bakerstock.repositorio.UsuarioRepository;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

@Component
public class ContrasenaTemporalInterceptor implements HandlerInterceptor {

	private final UsuarioRepository usuarioRepository;

	public ContrasenaTemporalInterceptor(UsuarioRepository usuarioRepository) {
		this.usuarioRepository = usuarioRepository;
	}

	@Override
	public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
		Authentication autenticacion = SecurityContextHolder.getContext().getAuthentication();
		if (autenticacion == null || !autenticacion.isAuthenticated()
				|| autenticacion instanceof org.springframework.security.authentication.AnonymousAuthenticationToken) {
			return true;
		}
		String correo = autenticacion.getName();
		Usuario usuario = usuarioRepository.findByCorreoIgnoreCase(correo).orElse(null);
		if (usuario == null || !usuario.isDebeCambiarContrasena()) {
			return true;
		}

		String ruta = request.getRequestURI();
		if (ruta.startsWith("/css/") || ruta.startsWith("/js/") || ruta.startsWith("/webjars/")
				|| ruta.equals("/login") || ruta.equals("/logout")
				|| ruta.equals("/recuperar") || ruta.equals("/restablecer")
				|| ruta.equals("/perfil") || ruta.equals("/perfil/contrasena")
				|| ruta.equals("/acceso-denegado") || ruta.startsWith("/error")) {
			return true;
		}
		response.sendRedirect("/perfil/contrasena");
		return false;
	}
}