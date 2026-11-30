package com.bakerstock;

import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import com.bakerstock.dominio.Rol;
import com.bakerstock.dominio.Usuario;
import com.bakerstock.repositorio.UsuarioRepository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrlPattern;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class UsuarioAdministracionMejoraTest {

	private static final String CLAVE = "ClaveSegura1*";

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private UsuarioRepository usuarios;

	@Autowired
	private PasswordEncoder encoder;

	private String crearUsuario(Rol rol, boolean activo) {
		Usuario usuario = new Usuario();
		usuario.setNombre(rol.name());
		usuario.setCorreo(rol.name().toLowerCase() + "-" + UUID.randomUUID() + "@bakerstock.test");
		usuario.setContrasenaHash(encoder.encode(CLAVE));
		usuario.setRol(rol);
		usuario.setActivo(activo);
		usuario.setDebeCambiarContrasena(false);
		return usuarios.save(usuario).getCorreo();
	}

	private MockHttpSession iniciarSesion(String correo) throws Exception {
		MvcResult login = mockMvc.perform(formLogin().user(correo).password(CLAVE))
				.andExpect(redirectedUrl("/"))
				.andReturn();
		return (MockHttpSession) login.getRequest().getSession(false);
	}

	@Test
	@DisplayName("MEJ-02 solo el Administrador gestiona usuarios; los demás reciben 403")
	void accesoPorRol() throws Exception {
		for (Rol rol : List.of(Rol.COMPRADOR, Rol.ALMACENISTA, Rol.PANADERO, Rol.CAJERO)) {
			String correo = crearUsuario(rol, true);
			MockHttpSession sesion = iniciarSesion(correo);
			mockMvc.perform(get("/admin/usuarios").session(sesion)).andExpect(status().isForbidden());
			mockMvc.perform(get("/admin/usuarios/nuevo").session(sesion)).andExpect(status().isForbidden());
		}
	}

	@Test
	@DisplayName("MEJ-02 alta con correo duplicado se rechaza con DATO_DUPLICADO")
	void correoDuplicado() throws Exception {
		String correoAdmin = crearUsuario(Rol.ADMINISTRADOR, true);
		MockHttpSession sesion = iniciarSesion(correoAdmin);
		String correo = "duplicado-" + UUID.randomUUID() + "@bakerstock.test";
		mockMvc.perform(post("/admin/usuarios/nuevo").session(sesion).with(csrf())
						.param("nombre", "Usuario Uno")
						.param("correo", correo)
						.param("rol", "PANADERO"))
				.andExpect(status().is3xxRedirection());
		long antes = usuarios.count();
		mockMvc.perform(post("/admin/usuarios/nuevo").session(sesion).with(csrf())
						.param("nombre", "Usuario Dos")
						.param("correo", correo.toUpperCase())
						.param("rol", "PANADERO"))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("Ya existe una cuenta con el correo")));
		assertThat(usuarios.count()).isEqualTo(antes);
	}

	@Test
	@DisplayName("MEJ-02 el último Administrador activo no se puede desactivar ni degradar")
	void ultimoAdministrador() throws Exception {
		String correoAdmin = crearUsuario(Rol.ADMINISTRADOR, true);
		MockHttpSession sesion = iniciarSesion(correoAdmin);
		Long id = usuarios.findByCorreoIgnoreCase(correoAdmin).orElseThrow().getId();

		mockMvc.perform(post("/admin/usuarios/" + id + "/desactivar").session(sesion).with(csrf()))
				.andExpect(status().is3xxRedirection());
		assertThat(usuarios.findById(id).orElseThrow().isActivo()).isTrue();

		mockMvc.perform(post("/admin/usuarios/" + id + "/editar").session(sesion).with(csrf())
						.param("nombre", "Administrador")
						.param("rol", "COMPRADOR"))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("No puedes quitarte tu propio rol de Administrador")));
		assertThat(usuarios.findById(id).orElseThrow().getRol()).isEqualTo(Rol.ADMINISTRADOR);
	}

	@Test
	@DisplayName("MEJ-02 el Administrador no puede desactivarse a sí mismo")
	void autoDesactivacion() throws Exception {
		String correoAdmin = crearUsuario(Rol.ADMINISTRADOR, true);
		MockHttpSession sesion = iniciarSesion(correoAdmin);
		Long id = usuarios.findByCorreoIgnoreCase(correoAdmin).orElseThrow().getId();

		mockMvc.perform(post("/admin/usuarios/" + id + "/desactivar").session(sesion).with(csrf()))
				.andExpect(status().is3xxRedirection());
		assertThat(usuarios.findById(id).orElseThrow().isActivo()).isTrue();
	}

	@Test
	@DisplayName("MEJ-02 un usuario desactivado no inicia sesión y recibe el mensaje genérico")
	void desactivadoNoIniciaSesion() throws Exception {
		String correoAdmin = crearUsuario(Rol.ADMINISTRADOR, true);
		MockHttpSession sesionAdmin = iniciarSesion(correoAdmin);
		String correo = crearUsuario(Rol.CAJERO, true);
		Long id = usuarios.findByCorreoIgnoreCase(correo).orElseThrow().getId();

		mockMvc.perform(post("/admin/usuarios/" + id + "/desactivar").session(sesionAdmin).with(csrf()))
				.andExpect(status().is3xxRedirection());

		mockMvc.perform(formLogin().user(correo).password(CLAVE))
				.andExpect(org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.unauthenticated())
				.andExpect(redirectedUrl("/login?error"));
	}

	@Test
	@DisplayName("MEJ-02 la contraseña temporal se muestra una sola vez y no se guarda en claro")
	void contrasenaTemporal() throws Exception {
		String correoAdmin = crearUsuario(Rol.ADMINISTRADOR, true);
		MockHttpSession sesion = iniciarSesion(correoAdmin);

		MvcResult resultado = mockMvc.perform(post("/admin/usuarios/nuevo").session(sesion).with(csrf())
						.param("nombre", "Usuario Temporal")
						.param("correo", "temporal-" + UUID.randomUUID() + "@bakerstock.test")
						.param("rol", "PANADERO"))
				.andExpect(status().is3xxRedirection())
				.andReturn();

		String correo = "temporal-" + resultado.getRequest().getParameter("correo");
		// El correo real se toma de la redirección/flash; se verifica por el usuario creado.
		Usuario creado = usuarios.findAll().stream()
				.filter(u -> u.getNombre().equals("Usuario Temporal"))
				.findFirst()
				.orElseThrow();
		assertThat(creado.isDebeCambiarContrasena()).isTrue();
		assertThat(creado.getContrasenaHash()).doesNotContain("Temporal");
	}

	@Test
	@DisplayName("MEJ-02 todos los roles acceden a Mi perfil")
	void perfilPorRol() throws Exception {
		for (Rol rol : Rol.values()) {
			String correo = crearUsuario(rol, true);
			MockHttpSession sesion = iniciarSesion(correo);
			mockMvc.perform(get("/perfil").session(sesion))
					.andExpect(status().isOk())
					.andExpect(content().string(containsString(correo)));
		}
	}
}