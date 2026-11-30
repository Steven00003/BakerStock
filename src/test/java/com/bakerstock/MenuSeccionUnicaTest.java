package com.bakerstock;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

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
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class MenuSeccionUnicaTest {

	private static final String CLAVE = "ClaveSegura1*";
	private static final Pattern SECCION = Pattern.compile(
			"(?s)<section[^>]*class=\"[^\"]*menu-seccion[^\"]*\"[^>]*data-seccion=\"([^\"]+)\"(.*?)</section>");
	private static final Pattern ENLACE = Pattern.compile("class=\"menu-enlace[^\"]*\"");
	private static final Pattern BARRA_LATERAL = Pattern.compile("(?s)<aside class=\"barra-lateral\".*?</aside>");
	private static final Pattern RUTA = Pattern.compile("data-ruta=\"([^\"]+)\"");

	@Autowired
	private MockMvc mockMvc;
	@Autowired
	private UsuarioRepository usuarios;
	@Autowired
	private PasswordEncoder encoder;

	private String html(Rol rol) throws Exception {
		Usuario usuario = new Usuario();
		usuario.setNombre(rol.name());
		usuario.setCorreo(rol.name().toLowerCase() + "-menu-" + UUID.randomUUID() + "@bakerstock.test");
		usuario.setContrasenaHash(encoder.encode(CLAVE));
		usuario.setRol(rol);
		usuario.setActivo(true);
		usuario = usuarios.save(usuario);
		MvcResult login = mockMvc.perform(formLogin().user(usuario.getCorreo()).password(CLAVE))
				.andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl("/"))
				.andReturn();
		MockHttpSession sesion = (MockHttpSession) login.getRequest().getSession(false);
		return mockMvc.perform(get("/").session(sesion))
				.andExpect(status().isOk())
				.andReturn().getResponse().getContentAsString();
	}

	private List<String> secciones(String html) {
		Matcher matcher = SECCION.matcher(html);
		List<String> resultado = new java.util.ArrayList<>();
		while (matcher.find()) {
			resultado.add(matcher.group(1));
		}
		return resultado;
	}

	private int enlacesEnSeccion(String html, String nombre) {
		Matcher matcher = SECCION.matcher(html);
		while (matcher.find()) {
			if (nombre.equals(matcher.group(1))) {
				Matcher enlaces = ENLACE.matcher(matcher.group(2));
				int total = 0;
				while (enlaces.find()) {
					total++;
				}
				return total;
			}
		}
		return 0;
	}

	private List<String> rutasDelMenu(String html) {
		Matcher barra = BARRA_LATERAL.matcher(html);
		assertThat(barra.find()).as("barra lateral presente").isTrue();
		Matcher rutas = RUTA.matcher(barra.group());
		List<String> resultado = new ArrayList<>();
		while (rutas.find()) {
			resultado.add(rutas.group(1));
		}
		return resultado;
	}

	@Test
	@DisplayName("REQ-BAK-M15 los cinco roles tienen secciones plegables solo con dos o más opciones")
	void seccionesConVariasOpciones() throws Exception {
		for (Rol rol : Rol.values()) {
			String html = html(rol);
			for (String seccion : secciones(html)) {
				assertThat(enlacesEnSeccion(html, seccion)).as("%s / %s", rol, seccion).isGreaterThanOrEqualTo(2);
			}
		}
	}

	@Test
	@DisplayName("REQ-BAK-M15 una sola opción visible se muestra como enlace directo")
	void enlacesDirectosPorRol() throws Exception {
		assertThat(html(Rol.ADMINISTRADOR)).doesNotContain("class=\"menu-enlace menu-enlace--directo\"");
		String comprador = html(Rol.COMPRADOR);
		assertThat(comprador).doesNotContain("class=\"menu-enlace menu-enlace--directo\"");
		assertThat(enlacesEnSeccion(comprador, "inventario")).as("Comprador / inventario").isEqualTo(2);
		assertThat(html(Rol.ALMACENISTA))
				.contains("class=\"menu-enlace menu-enlace--directo\" data-ruta=\"/compras/por-recibir\"");
		String panadero = html(Rol.PANADERO);
		assertThat(panadero).contains("class=\"menu-enlace menu-enlace--directo\" data-ruta=\"/insumos\"",
				"class=\"menu-enlace menu-enlace--directo\" data-ruta=\"/productos\"");
		assertThat(html(Rol.CAJERO)).doesNotContain("class=\"menu-enlace menu-enlace--directo\"");
	}

	@Test
	@DisplayName("REQ-BAK-M15 ninguna opción de enlace directo aparece además como sección plegable")
	void sinSeccionesDeUnaSolaOpcion() throws Exception {
		for (Rol rol : Rol.values()) {
			List<String> secciones = secciones(html(rol));
			assertThat(secciones).as(rol.name()).doesNotContain("insumos", "productos", "compras/por-recibir");
		}
	}

	@Test
	@DisplayName("REQ-BAK-M15 ninguna opción del menú se repite en ningún rol")
	void sinOpcionesRepetidas() throws Exception {
		for (Rol rol : Rol.values()) {
			assertThat(rutasDelMenu(html(rol))).as(rol.name()).doesNotHaveDuplicates();
		}
	}
}
