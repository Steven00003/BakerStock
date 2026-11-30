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
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * REQ-DESC-021: la edición de insumos es para Almacenista y Administrador.
 * Comprador, Panadero y Cajero reciben 403 al intentar hacerlo.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class InsumoEdicionPermisosTest {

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
				.andExpect(redirectedUrl("/"))
				.andReturn();
		return (MockHttpSession) login.getRequest().getSession(false);
	}

	private Insumo crearInsumo(String nombre) {
		Insumo insumo = new Insumo();
		insumo.setNombre(nombre);
		insumo.setUnidadBase(UnidadBase.G);
		insumo.setCategoria(Categoria.HARINAS);
		insumo.setStockMinimo(new java.math.BigDecimal("1000"));
		insumo.setActivo(true);
		return insumos.save(insumo);
	}

	private void comprobar403(Rol rol) throws Exception {
		Insumo insumo = crearInsumo("Harina protegida-" + UUID.randomUUID());
		MockHttpSession sesion = iniciarSesion(crearUsuario(rol));
		long antes = insumos.count();

		mockMvc.perform(get("/insumos/{id}/editar", insumo.getId()).session(sesion))
				.andExpect(status().isForbidden())
				.andExpect(content().string(containsString("Acceso denegado")));

		mockMvc.perform(post("/insumos/{id}/editar", insumo.getId()).session(sesion).with(csrf())
						.param("nombre", insumo.getNombre())
						.param("unidadBase", "G")
						.param("categoria", "HARINAS")
						.param("stockMinimo", "9999"))
				.andExpect(status().isForbidden());

		assertThat(insumos.findById(insumo.getId()).orElseThrow().getStockMinimo())
				.isEqualByComparingTo("1000");
		assertThat(insumos.count()).isEqualTo(antes);
	}

	@Test
	@DisplayName("REQ-DESC-021.6 el Comprador recibe 403 al intentar editar un insumo")
	void compradorRecibe403() throws Exception {
		comprobar403(Rol.COMPRADOR);
	}

	@Test
	@DisplayName("REQ-DESC-021.7 el Panadero recibe 403 al intentar editar un insumo")
	void panaderoRecibe403() throws Exception {
		comprobar403(Rol.PANADERO);
	}

	@Test
	@DisplayName("REQ-DESC-021.8 el Cajero recibe 403 al intentar editar un insumo")
	void cajeroRecibe403() throws Exception {
		comprobar403(Rol.CAJERO);
	}

	@Test
	@DisplayName("REQ-DESC-021.9 en la lista, Almacenista y Administrador ven Editar y Registrar; Comprador solo ve Ver detalle")
	void botonesSegunRol() throws Exception {
		Insumo insumo = crearInsumo("Harina de botones-" + UUID.randomUUID());

		MockHttpSession almacenista = iniciarSesion(crearUsuario(Rol.ALMACENISTA));
		mockMvc.perform(get("/insumos").session(almacenista))
				.andExpect(status().isOk())
				.andExpect(content().string(allOf(
						containsString("Editar"),
						containsString("Registrar insumo"))));

		MockHttpSession administrador = iniciarSesion(crearUsuario(Rol.ADMINISTRADOR));
		mockMvc.perform(get("/insumos").session(administrador))
				.andExpect(status().isOk())
				.andExpect(content().string(allOf(
						containsString("Editar"),
						containsString("Registrar insumo"))));

		MockHttpSession comprador = iniciarSesion(crearUsuario(Rol.COMPRADOR));
		mockMvc.perform(get("/insumos").session(comprador))
				.andExpect(status().isOk())
				.andExpect(content().string(allOf(
						containsString("Ver detalle"),
						not(containsString("Editar")),
						not(containsString("Registrar insumo")))));

		mockMvc.perform(get("/insumos/{id}/editar", insumo.getId()).session(comprador))
				.andExpect(status().isForbidden());
	}

}
