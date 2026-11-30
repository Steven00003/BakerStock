package com.bakerstock;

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

import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Página de aterrizaje pública en "/" (función ampliada del Product Owner) y
 * hoja de estilos compartida. Con sesión iniciada, "/" sigue mostrando el
 * inicio de siempre.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AterrizajeTest {

	private static final String CLAVE = "ClaveSegura1*";

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private UsuarioRepository usuarios;

	@Autowired
	private PasswordEncoder encoder;

	private MockHttpSession iniciarSesion(Rol rol) throws Exception {
		Usuario usuario = new Usuario();
		usuario.setNombre(rol.name());
		usuario.setCorreo(rol.name().toLowerCase() + "-" + UUID.randomUUID() + "@bakerstock.test");
		usuario.setContrasenaHash(encoder.encode(CLAVE));
		usuario.setRol(rol);
		usuario.setActivo(true);
		String correo = usuarios.save(usuario).getCorreo();
		MvcResult login = mockMvc.perform(formLogin().user(correo).password(CLAVE))
				.andExpect(redirectedUrl("/"))
				.andReturn();
		return (MockHttpSession) login.getRequest().getSession(false);
	}

	@Test
	@DisplayName("un visitante sin sesión ve la aterrizaje pública en \"/\": título, botón Iniciar sesión, características y pie UTS")
	void aterrizajePublica() throws Exception {
		mockMvc.perform(get("/"))
				.andExpect(status().isOk())
				.andExpect(content().string(allOf(
						containsString("BakerStock"),
						containsString("Iniciar sesión"),
						containsString("insumos"),
						containsString("FEFO"),
						containsString("recetas"),
						containsString("ventas"),
						containsString("roles"),
						containsString("Programación en Java · UTS"),
						containsString("Ana Sofía Gómez Arguello"),
						containsString("David Steven Patiño Rueda"),
						not(containsString("Cerrar sesión")))));
	}

	@Test
	@DisplayName("la aterrizaje, el login y la hoja de estilos del sitio están disponibles sin iniciar sesión")
	void hojaDeEstilosCompartida() throws Exception {
		mockMvc.perform(get("/"))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("/css/bakerstock.css")));

		mockMvc.perform(get("/login"))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("/css/bakerstock.css")));

		mockMvc.perform(get("/css/bakerstock.css"))
				.andExpect(status().isOk());
	}

	@Test
	@DisplayName("con sesión iniciada, \"/\" sigue mostrando el inicio en lugar de la aterrizaje")
	void conSesionMuestraInicio() throws Exception {
		MockHttpSession sesion = iniciarSesion(Rol.CAJERO);
		mockMvc.perform(get("/").session(sesion))
				.andExpect(status().isOk())
				.andExpect(content().string(allOf(
						containsString("Conectado como"),
						containsString("Cerrar sesión"),
						not(containsString("Iniciar sesión")))));
	}

}
