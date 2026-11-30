package com.bakerstock;

import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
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
import com.bakerstock.web.BusquedaRapidaController;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrlPattern;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class BusquedaRapidaTest {

	private static final String CLAVE = "ClaveSegura1*";

	@Autowired
	private MockMvc mockMvc;
	@Autowired
	private InsumoRepository insumos;
	@Autowired
	private com.bakerstock.repositorio.UsuarioRepository usuarios;
	@Autowired
	private PasswordEncoder encoder;

	private Usuario crearUsuario(Rol rol) {
		Usuario usuario = new Usuario();
		usuario.setNombre(rol.name());
		usuario.setCorreo(rol.name().toLowerCase() + "-busqueda-" + UUID.randomUUID() + "@bakerstock.test");
		usuario.setContrasenaHash(encoder.encode(CLAVE));
		usuario.setRol(rol);
		usuario.setActivo(true);
		return usuarios.save(usuario);
	}

	private MockHttpSession iniciarSesion(Rol rol) throws Exception {
		Usuario usuario = crearUsuario(rol);
		MvcResult login = mockMvc.perform(formLogin().user(usuario.getCorreo()).password(CLAVE))
				.andExpect(redirectedUrl("/"))
				.andReturn();
		return (MockHttpSession) login.getRequest().getSession(false);
	}

	private Insumo crearInsumo(String nombre) {
		Insumo insumo = new Insumo();
		insumo.setNombre(nombre);
		insumo.setUnidadBase(UnidadBase.G);
		insumo.setCategoria(Categoria.HARINAS);
		insumo.setStockMinimo(BigDecimal.ZERO);
		insumo.setActivo(true);
		return insumos.save(insumo);
	}

	@Test
	@DisplayName("AC-M10.16 una persona no autenticada es redirigida al iniciar sesión")
	void sinAutenticacionRedirige() throws Exception {
		mockMvc.perform(get("/buscar").param("q", "harina"))
				.andExpect(status().is3xxRedirection())
				.andExpect(redirectedUrlPattern("**/login"));
	}

	@Test
	@DisplayName("AC-M10.15 el Cajero recibe 403 y nunca ve insumos en /buscar")
	void cajeroRecibe403() throws Exception {
		String nombre = "HarinaCajero-" + UUID.randomUUID();
		crearInsumo(nombre);
		MockHttpSession sesion = iniciarSesion(Rol.CAJERO);
		mockMvc.perform(get("/buscar").param("q", "HarinaCajero").session(sesion))
				.andExpect(status().isForbidden())
				.andExpect(content().string(org.hamcrest.Matchers.not(containsString(nombre))));
	}

	@Test
	@DisplayName("AC-M10.17 con menos de dos caracteres la búsqueda devuelve lista vacía")
	void menosDeDosCaracteres() throws Exception {
		crearInsumo("HarinaCorta-" + UUID.randomUUID());
		MockHttpSession sesion = iniciarSesion(Rol.ADMINISTRADOR);
		mockMvc.perform(get("/buscar").param("q", "a").session(sesion))
				.andExpect(status().isOk())
				.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
				.andExpect(jsonPath("$", hasSize(0)));
	}

	@Test
	@DisplayName("AC-M10.18 la búsqueda devuelve máximo ocho insumos ordenados por nombre")
	void maximoOcho() throws Exception {
		String prefijo = "HarinaRapid-" + UUID.randomUUID();
		for (int i = 1; i <= 10; i++) {
			crearInsumo(prefijo + String.format("-%02d", i));
		}
		MockHttpSession sesion = iniciarSesion(Rol.ADMINISTRADOR);
		mockMvc.perform(get("/buscar").param("q", prefijo).session(sesion))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$", hasSize(8)))
				.andExpect(jsonPath("$[0].nombre", is(prefijo + "-01")))
				.andExpect(jsonPath("$[7].nombre", is(prefijo + "-08")));
	}

	@Test
	@DisplayName("AC-M10.23 una búsqueda sin coincidencias devuelve lista vacía")
	void sinResultados() throws Exception {
		MockHttpSession sesion = iniciarSesion(Rol.COMPRADOR);
		mockMvc.perform(get("/buscar").param("q", "SinCoincidencia-" + UUID.randomUUID()).session(sesion))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$", hasSize(0)));
	}

	@Test
	@DisplayName("AC-M10.19 el texto especial vuelve en JSON y el cliente lo inserta con textContent")
	void caracteresEspeciales() throws Exception {
		String nombre = "Harina <script>alert('x')</script> \"" + UUID.randomUUID();
		crearInsumo(nombre);
		MockHttpSession sesion = iniciarSesion(Rol.ALMACENISTA);
		mockMvc.perform(get("/buscar").param("q", "Harina <script>").session(sesion))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$[0].nombre", containsString("<script>")));

		String javascript = Files.readString(Path.of("src/main/resources/static/js/bakerstock.js"));
		assertThat(javascript).contains("textContent").doesNotContain("innerHTML");
	}

	@Test
	@DisplayName("AC-M10.18 la consulta usa una página de ocho elementos y no carga colecciones")
	void consultaPaginadaSinN1() {
		InsumoRepository repositorio = Mockito.mock(InsumoRepository.class);
		Mockito.when(repositorio.buscarRapido(Mockito.eq("har"), Mockito.any(Pageable.class)))
				.thenReturn(List.of());
		BusquedaRapidaController controlador = new BusquedaRapidaController(repositorio);
		Authentication autenticacion = new UsernamePasswordAuthenticationToken("admin@bakerstock.test", null,
				List.of(new SimpleGrantedAuthority("ROLE_ADMINISTRADOR")));

		controlador.buscar("har", autenticacion);

		Mockito.verify(repositorio).buscarRapido("har", PageRequest.of(0, 8));
		Mockito.verifyNoMoreInteractions(repositorio);
	}
}
