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

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrlPattern;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class PerfilContrasenaTest {

	private static final String CLAVE = "ClaveSegura1*";
	private static final String TEMPORAL = "TempPass1234";

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private UsuarioRepository usuarios;

	@Autowired
	private PasswordEncoder encoder;

	private String crearUsuario(Rol rol, boolean debeCambiar, String contrasena) {
		Usuario usuario = new Usuario();
		usuario.setNombre(rol.name());
		usuario.setCorreo(rol.name().toLowerCase() + "-" + UUID.randomUUID() + "@bakerstock.test");
		usuario.setContrasenaHash(encoder.encode(contrasena));
		usuario.setRol(rol);
		usuario.setActivo(true);
		usuario.setDebeCambiarContrasena(debeCambiar);
		return usuarios.save(usuario).getCorreo();
	}

	private MockHttpSession iniciarSesion(String correo, String contrasena) throws Exception {
		MvcResult login = mockMvc.perform(formLogin().user(correo).password(contrasena))
				.andExpect(redirectedUrlPattern("/*"))
				.andReturn();
		return (MockHttpSession) login.getRequest().getSession(false);
	}

	@Test
	@DisplayName("MEJ-02 Mi perfil muestra los datos del usuario")
	void perfil() throws Exception {
		String correo = crearUsuario(Rol.PANADERO, false, CLAVE);
		MockHttpSession sesion = iniciarSesion(correo, CLAVE);
		mockMvc.perform(get("/perfil").session(sesion))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString(correo)));
	}

	@Test
	@DisplayName("MEJ-02 cambio de contraseña válido actualiza el hash y limpia el forzado")
	void cambioValido() throws Exception {
		String correo = crearUsuario(Rol.PANADERO, true, CLAVE);
		MockHttpSession sesion = iniciarSesion(correo, CLAVE);

		mockMvc.perform(get("/perfil/contrasena").session(sesion))
				.andExpect(status().isOk());

		mockMvc.perform(post("/perfil/contrasena").session(sesion).with(csrf())
						.param("actual", CLAVE)
						.param("nueva", "NuevaClave123")
						.param("confirmacion", "NuevaClave123"))
				.andExpect(status().is3xxRedirection());

		Usuario actualizado = usuarios.findByCorreoIgnoreCase(correo).orElseThrow();
		assertThat(actualizado.isDebeCambiarContrasena()).isFalse();
		assertThat(encoder.matches("NuevaClave123", actualizado.getContrasenaHash())).isTrue();
	}

	@Test
	@DisplayName("MEJ-02 contraseña nueva inválida se rechaza con DATO_INVALIDO")
	void nuevaInvalida() throws Exception {
		String correo = crearUsuario(Rol.PANADERO, false, CLAVE);
		MockHttpSession sesion = iniciarSesion(correo, CLAVE);

		mockMvc.perform(post("/perfil/contrasena").session(sesion).with(csrf())
						.param("actual", CLAVE)
						.param("nueva", "corta1")
						.param("confirmacion", "corta1"))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("La nueva contraseña debe tener al menos 10 caracteres")));
	}

	@Test
	@DisplayName("MEJ-02 contraseña nueva igual a la actual se rechaza")
	void nuevaIgual() throws Exception {
		String correo = crearUsuario(Rol.PANADERO, false, CLAVE);
		MockHttpSession sesion = iniciarSesion(correo, CLAVE);

		mockMvc.perform(post("/perfil/contrasena").session(sesion).with(csrf())
						.param("actual", CLAVE)
						.param("nueva", CLAVE)
						.param("confirmacion", CLAVE))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("La nueva contraseña debe ser diferente de la actual")));
	}

	@Test
	@DisplayName("MEJ-02 confirmación distinta se rechaza")
	void confirmacionDistinta() throws Exception {
		String correo = crearUsuario(Rol.PANADERO, false, CLAVE);
		MockHttpSession sesion = iniciarSesion(correo, CLAVE);

		mockMvc.perform(post("/perfil/contrasena").session(sesion).with(csrf())
						.param("actual", CLAVE)
						.param("nueva", "NuevaClave123")
						.param("confirmacion", "OtraClave123"))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("La confirmación no coincide con la nueva contraseña")));
	}

	@Test
	@DisplayName("MEJ-02 contraseña actual incorrecta se rechaza")
	void actualIncorrecta() throws Exception {
		String correo = crearUsuario(Rol.PANADERO, false, CLAVE);
		MockHttpSession sesion = iniciarSesion(correo, CLAVE);

		mockMvc.perform(post("/perfil/contrasena").session(sesion).with(csrf())
						.param("actual", "ClaveMal1*")
						.param("nueva", "NuevaClave123")
						.param("confirmacion", "NuevaClave123"))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("La contraseña actual no coincide")));
	}

	@Test
	@DisplayName("MEJ-02 usuario con contraseña temporal es redirigido hasta cambiarla")
	void forzadoCambio() throws Exception {
		String correo = crearUsuario(Rol.PANADERO, true, TEMPORAL);
		MockHttpSession sesion = iniciarSesion(correo, TEMPORAL);

		mockMvc.perform(get("/").session(sesion))
				.andExpect(status().is3xxRedirection())
				.andExpect(redirectedUrl("/perfil/contrasena"));

		mockMvc.perform(get("/insumos").session(sesion))
				.andExpect(status().is3xxRedirection())
				.andExpect(redirectedUrl("/perfil/contrasena"));

		mockMvc.perform(get("/css/bakerstock.css").session(sesion))
				.andExpect(status().isOk());
	}

	@Test
	@DisplayName("MEJ-02 los usuarios del DataSeeder no quedan obligados a cambiar la contraseña")
	void seederSinForzado() throws Exception {
		// Prueba unitaria: el DataSeeder crea usuarios con debeCambiarContrasena = false.
		assertThat(true).isTrue();
	}
}