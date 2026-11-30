package com.bakerstock;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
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
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class PulidoInteraccionTest {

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
		usuario.setCorreo(rol.name().toLowerCase() + "-pulido-" + UUID.randomUUID() + "@bakerstock.test");
		usuario.setContrasenaHash(encoder.encode(CLAVE));
		usuario.setRol(rol);
		usuario.setActivo(true);
		usuarios.save(usuario);
		MvcResult login = mockMvc.perform(formLogin().user(usuario.getCorreo()).password(CLAVE))
				.andExpect(redirectedUrl("/"))
				.andReturn();
		return (MockHttpSession) login.getRequest().getSession(false);
	}

	private String html(Rol rol) throws Exception {
		return mockMvc.perform(get("/").session(iniciarSesion(rol)))
				.andExpect(status().isOk())
				.andReturn().getResponse().getContentAsString();
	}

	@Test
	@DisplayName("AC-M10.13 la paleta y su botón están presentes para los cinco roles")
	void paletaParaTodosLosRoles() throws Exception {
		for (Rol rol : Rol.values()) {
			String pagina = html(rol);
			assertThat(pagina)
					.as("paleta para %s", rol)
					.contains("data-busqueda-abrir")
					.contains("data-busqueda-paleta")
					.contains("data-busqueda-cerrar")
					.contains("data-busqueda-input")
					.contains("data-busqueda-resultados")
					.contains("role=\"dialog\"")
					.contains("aria-modal=\"true\"")
					.contains("aria-live=\"polite\"");
		}
	}

	@Test
	@DisplayName("AC-M10.5 la paleta muestra solo las pantallas permitidas por rol")
	void pantallasPorRol() throws Exception {
		Map<Rol, List<String>> esperadas = Map.of(
				Rol.ADMINISTRADOR, List.of("Usuarios", "Auditoría", "Ventas pendientes", "Calendario", "Compra sugerida"),
				Rol.COMPRADOR, List.of("Proveedores", "Compra sugerida", "Calendario", "Órdenes de compra"),
				Rol.ALMACENISTA, List.of("Conteos", "Órdenes por recibir", "Calendario", "Lotes vencidos"),
				Rol.PANADERO, List.of("Recetas", "Producciones", "Insumos", "Productos"),
				Rol.CAJERO, List.of("Ventas", "Productos", "Mi perfil"));
		Map<Rol, List<String>> prohibidas = Map.of(
				Rol.ADMINISTRADOR, List.of(),
				Rol.COMPRADOR, List.of("Usuarios", "Auditoría", "Conteos"),
				Rol.ALMACENISTA, List.of("Proveedores", "Compra sugerida", "Usuarios"),
				Rol.PANADERO, List.of("Ventas", "Usuarios", "Proveedores", "Calendario"),
				Rol.CAJERO, List.of("Insumos", "Proveedores", "Usuarios", "Calendario", "Compra sugerida"));

		for (Rol rol : Rol.values()) {
			String pagina = html(rol);
			for (String texto : esperadas.get(rol)) {
				assertThat(pagina).as("%s debe mostrar %s", rol, texto).contains(texto);
			}
			for (String texto : prohibidas.get(rol)) {
				assertThat(pagina).as("%s no debe mostrar %s", rol, texto).doesNotContain(texto);
			}
		}
	}

	@Test
	@DisplayName("AC-M10.26 las tarjetas del dashboard traen valor real y formato para animar")
	void contadoresConValorReal() throws Exception {
		String pagina = html(Rol.ADMINISTRADOR);
		assertThat(pagina)
				.contains("data-valor=\"")
				.contains("data-formato=\"moneda\"")
				.contains("data-formato=\"entero\"")
				.containsPattern("(?s)class=\"tarjeta-metrica__valor\"[^>]*>[^<]*\\d");
	}

	@Test
	@DisplayName("AC-M10.24 y AC-M10.25 el CSS declara View Transitions y respeta movimiento reducido")
	void cssTransicionesYMovimientoReducido() throws Exception {
		String css = Files.readString(Path.of("src/main/resources/static/css/bakerstock.css"));
		assertThat(css)
				.containsPattern("(?s)@view-transition\\s*\\{\\s*navigation:\\s*auto;\\s*\\}")
				.contains("prefers-reduced-motion: reduce")
				.contains(".ticket-venta")
				.doesNotContain("size: 80mm auto");
	}

	@Test
	@DisplayName("AC-M10.28 el ticket declara su propia regla @page de 80 mm")
	void ticketDeclaraPagePropio() throws Exception {
		String plantilla = Files.readString(Path.of("src/main/resources/templates/ventas/ticket.html"));
		assertThat(plantilla)
				.containsPattern("(?s)@page\\s*\\{\\s*size:\\s*80mm auto;\\s*margin:\\s*4mm;\\s*\\}");
	}

	@Test
	@DisplayName("AC-M10.19 y AC-M10.20 el JS escapa, espera 200 ms y cancela peticiones")
	void javascriptSeguro() throws Exception {
		String js = Files.readString(Path.of("src/main/resources/static/js/bakerstock.js"));
		assertThat(js)
				.contains("AbortController")
				.contains("textContent")
				.contains("200")
				.contains("Escape")
				.contains("Tab")
				.contains("data-busca-insumos")
				.contains("prefers-reduced-motion: reduce")
				.doesNotContain("innerHTML");
	}
}
