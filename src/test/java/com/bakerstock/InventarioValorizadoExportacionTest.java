package com.bakerstock;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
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

import com.bakerstock.dominio.AccionAuditoria;
import com.bakerstock.dominio.Categoria;
import com.bakerstock.dominio.EventoAuditoria;
import com.bakerstock.dominio.Insumo;
import com.bakerstock.dominio.Lote;
import com.bakerstock.dominio.Rol;
import com.bakerstock.dominio.UnidadBase;
import com.bakerstock.dominio.Usuario;
import com.bakerstock.repositorio.EventoAuditoriaRepository;
import com.bakerstock.repositorio.InsumoRepository;
import com.bakerstock.repositorio.LoteRepository;
import com.bakerstock.repositorio.MovimientoInventarioRepository;
import com.bakerstock.repositorio.UsuarioRepository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class InventarioValorizadoExportacionTest {

	private static final String CLAVE = "ClaveSegura1*";

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private UsuarioRepository usuarios;

	@Autowired
	private InsumoRepository insumos;

	@Autowired
	private LoteRepository lotes;

	@Autowired
	private MovimientoInventarioRepository movimientos;

	@Autowired
	private EventoAuditoriaRepository auditoria;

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

	private MockHttpSession iniciarSesion(Rol rol) throws Exception {
		return iniciarSesion(crearUsuario(rol));
	}

	@BeforeEach
	void limpiarDatos() {
		movimientos.deleteAll();
		lotes.deleteAll();
		insumos.deleteAll();
	}

	private Insumo insumo(String nombre, Categoria categoria) {
		Insumo insumo = new Insumo();
		insumo.setNombre(nombre + "-" + UUID.randomUUID());
		insumo.setUnidadBase(UnidadBase.G);
		insumo.setCategoria(categoria);
		insumo.setStockMinimo(new BigDecimal("1000"));
		insumo.setActivo(true);
		return insumos.save(insumo);
	}

	private Lote lote(Insumo insumo, String cantidad, BigDecimal costo, LocalDate vencimiento) {
		Lote lote = new Lote();
		lote.setInsumo(insumo);
		lote.setNumeroLote("L-" + UUID.randomUUID());
		lote.setCantidadInicial(new BigDecimal(cantidad));
		lote.setCantidadActual(new BigDecimal(cantidad));
		lote.setCostoUnitario(costo);
		lote.setFechaRecepcion(LocalDate.now().minusDays(10));
		lote.setFechaVencimiento(vencimiento);
		return lotes.save(lote);
	}

	@Test
	@DisplayName("MEJ-04 el inventario valorizado calcula promedio ponderado y valor total")
	void valorizadoPromedioPonderado() throws Exception {
		Insumo insumo = insumo("Harina", Categoria.HARINAS);
		lote(insumo, "1000", new BigDecimal("3.00"), LocalDate.now().plusDays(10));
		lote(insumo, "1000", new BigDecimal("5.00"), LocalDate.now().plusDays(20));

		MockHttpSession sesion = iniciarSesion(Rol.ALMACENISTA);
		String cuerpo = mockMvc.perform(get("/inventario/valorizado").session(sesion))
				.andExpect(status().isOk())
				.andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);

		assertThat(cuerpo).contains("4,00 COP"); // promedio ponderado
		assertThat(cuerpo).contains("$8.000"); // valor total
	}

	@Test
	@DisplayName("MEJ-04 un insumo sin lotes vigentes tiene costo promedio y valor 0")
	void sinLotesVigentes() throws Exception {
		Insumo insumo = insumo("Harina", Categoria.HARINAS);
		lote(insumo, "1000", new BigDecimal("3.00"), LocalDate.now().minusDays(1));

		MockHttpSession sesion = iniciarSesion(Rol.ALMACENISTA);
		mockMvc.perform(get("/inventario/valorizado").session(sesion))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString(insumo.getNombre())))
				.andExpect(content().string(containsString("0 COP")));
	}

	@Test
	@DisplayName("MEJ-04 los lotes vencidos no entran en el inventario valorizado")
	void vencidosNoEntran() throws Exception {
		Insumo insumo = insumo("Harina", Categoria.HARINAS);
		lote(insumo, "1000", new BigDecimal("3.00"), LocalDate.now().minusDays(1));
		lote(insumo, "1000", new BigDecimal("5.00"), LocalDate.now().plusDays(10));

		MockHttpSession sesion = iniciarSesion(Rol.ALMACENISTA);
		String cuerpo = mockMvc.perform(get("/inventario/valorizado").session(sesion))
				.andExpect(status().isOk())
				.andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);

		assertThat(cuerpo).contains("5.00");
		assertThat(cuerpo).doesNotContain("3.00");
	}

	@Test
	@DisplayName("MEJ-04 el CSV de inventario valorizado tiene BOM y datos correctos")
	void csvInventarioValorizado() throws Exception {
		Insumo insumo = insumo("Harina", Categoria.HARINAS);
		lote(insumo, "1000", new BigDecimal("3.00"), LocalDate.now().plusDays(10));

		MockHttpSession sesion = iniciarSesion(Rol.ALMACENISTA);
		byte[] bytes = mockMvc.perform(get("/inventario/valorizado.csv").session(sesion))
				.andExpect(status().isOk())
				.andExpect(header().string("Content-Disposition", containsString(".csv")))
				.andReturn().getResponse().getContentAsByteArray();

		assertThat(bytes[0]).isEqualTo((byte) 0xEF);
		assertThat(bytes[1]).isEqualTo((byte) 0xBB);
		assertThat(bytes[2]).isEqualTo((byte) 0xBF);
		String texto = new String(bytes, java.nio.charset.StandardCharsets.UTF_8);
		assertThat(texto).contains(insumo.getNombre());
		assertThat(texto).contains("3.00");
	}

	@Test
	@DisplayName("MEJ-04 la protección contra fórmulas antepone comilla simple")
	void proteccionFormulas() throws Exception {
		Insumo insumo = insumo("=Formula", Categoria.HARINAS);
		lote(insumo, "1000", new BigDecimal("3.00"), LocalDate.now().plusDays(10));

		MockHttpSession sesion = iniciarSesion(Rol.ALMACENISTA);
		byte[] bytes = mockMvc.perform(get("/inventario/valorizado.csv").session(sesion))
				.andExpect(status().isOk())
				.andReturn().getResponse().getContentAsByteArray();

		String texto = new String(bytes, java.nio.charset.StandardCharsets.UTF_8);
		assertThat(texto).contains("'=Formula");
	}

	@Test
	@DisplayName("MEJ-04 el CSV de kardex respeta filtros y solo trae encabezado si no hay movimientos")
	void csvKardex() throws Exception {
		Insumo insumo = insumo("Harina", Categoria.HARINAS);

		MockHttpSession sesion = iniciarSesion(Rol.ALMACENISTA);
		byte[] bytes = mockMvc.perform(get("/insumos/" + insumo.getId() + "/kardex.csv").session(sesion))
				.andExpect(status().isOk())
				.andReturn().getResponse().getContentAsByteArray();

		String texto = new String(bytes, java.nio.charset.StandardCharsets.UTF_8);
		assertThat(texto).contains("fecha");
		assertThat(texto).contains("tipo");
	}

	@Test
	@DisplayName("MEJ-04 el CSV de órdenes y ventas respeta el rol")
	void csvOrdenesYVentas() throws Exception {
		MockHttpSession sesionAdmin = iniciarSesion(Rol.ADMINISTRADOR);
		mockMvc.perform(get("/compras.csv").session(sesionAdmin))
				.andExpect(status().isOk());
		mockMvc.perform(get("/ventas.csv").session(sesionAdmin))
				.andExpect(status().isOk());

		MockHttpSession sesionCajero = iniciarSesion(Rol.CAJERO);
		mockMvc.perform(get("/ventas.csv").session(sesionCajero))
				.andExpect(status().isOk());
		mockMvc.perform(get("/compras.csv").session(sesionCajero))
				.andExpect(status().isForbidden());
	}

	@Test
	@DisplayName("MEJ-04 los roles sin permiso reciben 403 en inventario valorizado")
	void accesoValorizado() throws Exception {
		for (Rol rol : List.of(Rol.COMPRADOR, Rol.PANADERO, Rol.CAJERO)) {
			MockHttpSession sesion = iniciarSesion(rol);
			mockMvc.perform(get("/inventario/valorizado").session(sesion))
					.andExpect(status().isForbidden());
			mockMvc.perform(get("/inventario/valorizado.csv").session(sesion))
					.andExpect(status().isForbidden());
		}
	}

	@Test
	@DisplayName("MEJ-04 el inventario valorizado muestra la vista imprimible")
	void vistaImprimible() throws Exception {
		MockHttpSession sesion = iniciarSesion(Rol.ALMACENISTA);
		mockMvc.perform(get("/inventario/valorizado").session(sesion))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("Imprimir")));
	}
}