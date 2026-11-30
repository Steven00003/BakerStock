package com.bakerstock;

import java.util.UUID;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.Pageable;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import com.bakerstock.dominio.AccionAuditoria;
import com.bakerstock.dominio.Rol;
import com.bakerstock.dominio.Usuario;
import com.bakerstock.repositorio.EventoAuditoriaRepository;
import com.bakerstock.repositorio.UsuarioRepository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AccesoDenegadoPaginaTest {

	private static final String CLAVE = "ClaveSegura1*";

	@Autowired
	private MockMvc mockMvc;
	@Autowired
	private UsuarioRepository usuarios;
	@Autowired
	private EventoAuditoriaRepository auditoria;
	@Autowired
	private PasswordEncoder encoder;

	@Test
	@DisplayName("REQ-BAK-M15 el 403 renderiza error/403.html y sigue auditando ACCESO_DENEGADO")
	void pagina403YAuditoria() throws Exception {
		Usuario usuario = new Usuario();
		usuario.setNombre("Cajero");
		usuario.setCorreo("cajero-403-" + UUID.randomUUID() + "@bakerstock.test");
		usuario.setContrasenaHash(encoder.encode(CLAVE));
		usuario.setRol(Rol.CAJERO);
		usuario.setActivo(true);
		usuario = usuarios.save(usuario);
		MvcResult login = mockMvc.perform(formLogin().user(usuario.getCorreo()).password(CLAVE))
				.andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl("/"))
				.andReturn();
		MockHttpSession sesion = (MockHttpSession) login.getRequest().getSession(false);
		long antes = auditoria.buscar(usuario.getCorreo(), AccionAuditoria.ACCESO_DENEGADO, null, null,
				Pageable.unpaged()).getTotalElements();

		MvcResult respuesta = mockMvc.perform(get("/compras/nueva").session(sesion))
				.andExpect(status().isForbidden())
				.andExpect(content().string(containsString("Acceso denegado — BakerStock")))
				.andExpect(content().string(containsString("class=\"pagina-error\"")))
				.andExpect(content().string(containsString("class=\"error-codigo\">403")))
				.andExpect(content().string(containsString("Volver al inicio")))
				.andReturn();

		assertThat(respuesta.getResponse().getContentAsString()).doesNotContain("<h1>Acceso denegado</h1>");
		long despues = auditoria.buscar(usuario.getCorreo(), AccionAuditoria.ACCESO_DENEGADO, null, null,
				Pageable.unpaged()).getTotalElements();
		assertThat(despues).isEqualTo(antes + 1);
	}
}
