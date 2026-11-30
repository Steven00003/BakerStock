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

import com.bakerstock.dominio.Categoria;
import com.bakerstock.dominio.Insumo;
import com.bakerstock.dominio.Rol;
import com.bakerstock.dominio.UnidadBase;
import com.bakerstock.dominio.Usuario;
import com.bakerstock.repositorio.InsumoRepository;
import com.bakerstock.repositorio.UsuarioRepository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * REQ-DESC-023: el mensaje del detalle se actualiza a «Este insumo no tiene
 * lotes» (decisión del Product Owner; cambia el texto de AC-026.3).
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class InsumoDetalleVacioTest {

	private static final String CLAVE = "ClaveSegura1*";

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private UsuarioRepository usuarios;

	@Autowired
	private InsumoRepository insumos;

	@Autowired
	private PasswordEncoder encoder;

	private String crearUsuario(Rol rol) {
		Usuario usuario = new Usuario();
		usuario.setNombre(rol.name());
		usuario.setCorreo(rol.name().toLowerCase() + "-" + UUID.randomUUID() + "@bakerstock.test");
		usuario.setContrasenaHash(encoder.encode(CLAVE));
		usuario.setRol(rol);
		usuario.setActivo(true);
		return usuarios.save(usuario).getCorreo();
	}

	private MockHttpSession iniciarSesion(String correo) throws Exception {
		MvcResult login = mockMvc.perform(formLogin().user(correo).password(CLAVE))
				.andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl("/"))
				.andReturn();
		return (MockHttpSession) login.getRequest().getSession(false);
	}

	private Insumo crearInsumoSinLotes(String nombre) {
		Insumo insumo = new Insumo();
		insumo.setNombre(nombre);
		insumo.setUnidadBase(UnidadBase.ML);
		insumo.setCategoria(Categoria.OTROS);
		insumo.setStockMinimo(new java.math.BigDecimal("250"));
		insumo.setActivo(true);
		return insumos.save(insumo);
	}

	@Test
	@DisplayName("REQ-DESC-023.1 un insumo sin lotes muestra stock 0, «Este insumo no tiene lotes» y no la tabla de lotes")
	void mensajeSinLotes() throws Exception {
		Insumo insumo = crearInsumoSinLotes("Colorante vegetal-" + UUID.randomUUID());
		MockHttpSession sesion = iniciarSesion(crearUsuario(Rol.ALMACENISTA));

		String cuerpo = mockMvc.perform(get("/insumos/{id}", insumo.getId()).session(sesion))
				.andExpect(status().isOk())
				.andReturn()
				.getResponse()
				.getContentAsString(java.nio.charset.StandardCharsets.UTF_8);

		assertThat(cuerpo).contains("Este insumo no tiene lotes");
		assertThat(cuerpo).contains("Stock total");
		assertThat(cuerpo).contains("0");
		assertThat(cuerpo).doesNotContain("Número de lote");
		assertThat(cuerpo).doesNotContain("Sin lotes registrados");
	}

	@Test
	@DisplayName("REQ-DESC-023.2 el mensaje nuevo es visible para Almacenista, Administrador, Comprador y Panadero")
	void mensajeVisibleParaRolAutorizado() throws Exception {
		for (Rol rol : new Rol[] { Rol.ADMINISTRADOR, Rol.COMPRADOR, Rol.PANADERO }) {
			Insumo insumo = crearInsumoSinLotes("Esencia de vainilla-" + UUID.randomUUID());
			MockHttpSession sesion = iniciarSesion(crearUsuario(rol));
			mockMvc.perform(get("/insumos/{id}", insumo.getId()).session(sesion))
					.andExpect(status().isOk())
					.andExpect(content().string(allOf(
							containsString("Este insumo no tiene lotes"),
							not(containsString("Número de lote")))));
		}
	}

}
