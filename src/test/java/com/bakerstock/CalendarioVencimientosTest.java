package com.bakerstock;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.core.io.ClassPathResource;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import com.bakerstock.dominio.Categoria;
import com.bakerstock.dominio.Insumo;
import com.bakerstock.dominio.Lote;
import com.bakerstock.dominio.Proveedor;
import com.bakerstock.dominio.Rol;
import com.bakerstock.dominio.UnidadBase;
import com.bakerstock.dominio.Usuario;
import com.bakerstock.repositorio.InsumoRepository;
import com.bakerstock.repositorio.LoteRepository;
import com.bakerstock.repositorio.ProveedorRepository;
import com.bakerstock.repositorio.UsuarioRepository;
import com.bakerstock.web.CalendarioVencimientos;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class CalendarioVencimientosTest {

	private static final String CLAVE = "ClaveSegura1*";
	private static final ZoneId ZONA = ZoneId.of("America/Bogota");
	private static final LocalDate HOY = LocalDate.of(2026, 11, 30);
	private static final Instant INSTANTE = Instant.parse("2026-11-30T12:00:00Z");
	private static final String VACIO = "No hay lotes por vencer en este mes";

	@MockBean
	private Clock clock;

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private UsuarioRepository usuarios;

	@Autowired
	private InsumoRepository insumos;

	@Autowired
	private LoteRepository lotes;

	@Autowired
	private ProveedorRepository proveedores;

	@Autowired
	private PasswordEncoder encoder;

	@BeforeEach
	void preparar() {
		Mockito.when(clock.instant()).thenReturn(INSTANTE);
		Mockito.when(clock.getZone()).thenReturn(ZONA);
		lotes.deleteAll();
	}

	@DisplayName("AC-M09.1 y AC-M09.21 ◆ cuadrícula de lunes a domingo con hoy resaltado y encabezados")
	@Test
	void cuadriculaConHoyResaltado() throws Exception {
		lote(insumo("Harina calendario"), proveedor("Proveedor cuadrícula"), "100", HOY, "L-CUADRICULA");
		MockHttpSession sesion = iniciarSesion(Rol.ADMINISTRADOR);

		mockMvc.perform(get("/lotes/calendario").param("mes", "2026-11").session(sesion))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("Calendario de vencimientos")))
				.andExpect(content().string(containsString("<th scope=\"col\">Lunes</th>")))
				.andExpect(content().string(containsString("<th scope=\"col\">Domingo</th>")))
				.andExpect(content().string(containsString("aria-label=\"30 de noviembre: 1 lote\"")))
				.andExpect(content().string(containsString("aria-current=\"date\"")));
	}

	@DisplayName("AC-M09.2, AC-M09.3 y AC-M09.12 ◆ chips rojo, ámbar y verde en los bordes de 3 y 4 días")
	@Test
	void chipsPorColorEnLosBordes() throws Exception {
		Insumo insumo = insumo("Insumo colores");
		Proveedor proveedor = proveedor("Proveedor colores");
		lote(insumo, proveedor, "10", HOY.minusDays(2), "L-ROJO");
		lote(insumo, proveedor, "10", HOY, "L-HOY");
		lote(insumo, proveedor, "10", HOY.plusDays(1), "L-MANANA");
		lote(insumo, proveedor, "10", HOY.plusDays(3), "L-TRES");
		lote(insumo, proveedor, "10", HOY.plusDays(4), "L-CUATRO");
		lote(insumo, proveedor, "10", HOY.plusDays(10), "L-DIEZ");
		MockHttpSession sesion = iniciarSesion(Rol.ALMACENISTA);

		mockMvc.perform(get("/lotes/calendario").param("mes", "2026-11").session(sesion))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("data-dia=\"2026-11-28\" data-estado=\"rojo\"")))
				.andExpect(content().string(containsString("data-dia=\"2026-11-30\" data-estado=\"ambar\"")));
		mockMvc.perform(get("/lotes/calendario").param("mes", "2026-12").session(sesion))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("data-dia=\"2026-12-01\" data-estado=\"ambar\"")))
				.andExpect(content().string(containsString("data-dia=\"2026-12-03\" data-estado=\"ambar\"")))
				.andExpect(content().string(containsString("data-dia=\"2026-12-04\" data-estado=\"verde\"")))
				.andExpect(content().string(containsString("data-dia=\"2026-12-10\" data-estado=\"verde\"")));
	}

	@DisplayName("AC-M09.7 y AC-M09.13 ◆ lote vencido con saldo cuenta; vencido con cantidad 0 no aparece")
	@Test
	void vencidoConSaldoYVencidoConCero() throws Exception {
		Insumo insumo = insumo("Insumo saldo cero");
		Proveedor proveedor = proveedor("Proveedor saldo cero");
		lote(insumo, proveedor, "10", HOY.minusDays(2), "L-VENCIDO-SALDO");
		lote(insumo, proveedor, "0", HOY.minusDays(1), "L-VENCIDO-CERO");
		MockHttpSession sesion = iniciarSesion(Rol.ADMINISTRADOR);

		mockMvc.perform(get("/lotes/calendario").param("mes", "2026-11").session(sesion))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("aria-label=\"28 de noviembre: 1 lote\"")))
				.andExpect(content().string(containsString("data-resumen=\"vencidos\">1<")))
				.andExpect(content().string(not(containsString("aria-label=\"29 de noviembre: 1 lote\""))))
				.andExpect(content().string(not(containsString("L-VENCIDO-CERO"))));
	}

	@DisplayName("AC-M09.8 ◆ mes sin lotes muestra estado vacío y resumen en cero")
	@Test
	void mesSinLotesMuestraEstadoVacio() throws Exception {
		MockHttpSession sesion = iniciarSesion(Rol.COMPRADOR);

		mockMvc.perform(get("/lotes/calendario").param("mes", "2026-10").session(sesion))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString(VACIO)))
				.andExpect(content().string(containsString("data-resumen=\"total\">0<")))
				.andExpect(content().string(containsString("No hay lotes que vencen este día")));
	}

	@DisplayName("AC-M09.6 y AC-M09.19 ◆ mes ausente o inválido cae al mes actual del Clock")
	@Test
	void mesInvalidoCaeAlMesActual() throws Exception {
		lote(insumo("Insumo mes actual"), proveedor("Proveedor mes actual"), "10", HOY, "L-MES-ACTUAL");
		MockHttpSession sesion = iniciarSesion(Rol.ADMINISTRADOR);

		mockMvc.perform(get("/lotes/calendario").param("mes", "2026-13").session(sesion))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("Noviembre 2026")))
				.andExpect(content().string(containsString("aria-label=\"30 de noviembre: 1 lote\"")));
		mockMvc.perform(get("/lotes/calendario").session(sesion))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("Noviembre 2026")));
	}

	@DisplayName("AC-M09.5 y AC-M09.17 ◆ navegación al mes anterior, siguiente y cambio de año")
	@Test
	void navegacionYCambioDeAnio() throws Exception {
		Insumo insumo = insumo("Insumo enero");
		lote(insumo, proveedor("Proveedor enero"), "10", LocalDate.of(2027, 1, 15), "L-ENERO");
		MockHttpSession sesion = iniciarSesion(Rol.ADMINISTRADOR);

		mockMvc.perform(get("/lotes/calendario").param("mes", "2026-12").session(sesion))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("mes=2026-11")))
				.andExpect(content().string(containsString("mes=2027-01")))
				.andExpect(content().string(containsString(">Hoy</a>")));
		mockMvc.perform(get("/lotes/calendario").param("mes", "2027-01").session(sesion))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("Enero 2027")))
				.andExpect(content().string(containsString("aria-label=\"15 de enero: 1 lote\"")));
	}

	@DisplayName("AC-M09.18 ◆ febrero bisiesto incluye el 29 de febrero")
	@Test
	void febreroBisiesto() throws Exception {
		lote(insumo("Insumo bisiesto"), proveedor("Proveedor bisiesto"), "10",
				LocalDate.of(2024, 2, 29), "L-BISIESTO");
		MockHttpSession sesion = iniciarSesion(Rol.ALMACENISTA);

		mockMvc.perform(get("/lotes/calendario").param("mes", "2024-02").session(sesion))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("data-dia=\"2024-02-29\"")))
				.andExpect(content().string(containsString("aria-label=\"29 de febrero: 1 lote\"")));
	}

	@DisplayName("AC-M09.15 y AC-M09.20 ◆ varios lotes el mismo día y enlaces según el rol")
	@Test
	void panelDelDiaConDatosYEnlacesPorRol() throws Exception {
		Insumo insumo = insumo("Insumo panel");
		Proveedor proveedor = proveedor("Proveedor panel");
		Lote primero = lote(insumo, proveedor, "1234", HOY, "L-PANEL-UNO");
		Lote segundo = lote(insumo, proveedor, "5678", HOY, "L-PANEL-DOS");

		String htmlAdmin = html("2026-11-30", Rol.ADMINISTRADOR);
		assertThat(htmlAdmin).contains("aria-label=\"30 de noviembre: 2 lotes\"")
				.contains(insumo.getNombre())
				.contains("L-PANEL-UNO")
				.contains("L-PANEL-DOS")
				.contains("1234")
				.contains(proveedor.getNombre())
				.contains("/lotes/" + primero.getId() + "/trazabilidad");

		String htmlAlmacenista = html("2026-11-30", Rol.ALMACENISTA);
		assertThat(htmlAlmacenista).contains("/lotes/" + segundo.getId() + "/trazabilidad");

		String htmlComprador = html("2026-11-30", Rol.COMPRADOR);
		assertThat(htmlComprador)
				.contains("/insumos/" + insumo.getId())
				.doesNotContain("/trazabilidad");
	}

	@DisplayName("AC-M09.9 y AC-M09.23 ◆ acceso por rol y enlace en el menú de Inventario")
	@Test
	void accesoYEnlaceEnMenuPorRol() throws Exception {
		for (Rol rol : List.of(Rol.ADMINISTRADOR, Rol.ALMACENISTA, Rol.COMPRADOR)) {
			MockHttpSession sesion = iniciarSesion(rol);
			mockMvc.perform(get("/lotes/calendario").session(sesion)).andExpect(status().isOk());
			mockMvc.perform(get("/").session(sesion))
					.andExpect(status().isOk())
					.andExpect(content().string(containsString("data-ruta=\"/lotes/calendario\"")));
		}
		for (Rol rol : List.of(Rol.PANADERO, Rol.CAJERO)) {
			MockHttpSession sesion = iniciarSesion(rol);
			mockMvc.perform(get("/lotes/calendario").session(sesion))
					.andExpect(status().isForbidden());
			mockMvc.perform(get("/").session(sesion))
					.andExpect(status().isOk())
					.andExpect(content().string(not(containsString("data-ruta=\"/lotes/calendario\""))));
		}
	}

	@DisplayName("AC-M09.23 ◆ botones de entrada desde lotes vencidos y desde alertas por vencimiento")
	@Test
	void entradasDesdeVencidosYAlertas() throws Exception {
		lote(insumo("Insumo entradas"), proveedor("Proveedor entradas"), "10", HOY, "L-ENTRADAS");

		mockMvc.perform(get("/lotes/vencidos").session(iniciarSesion(Rol.ADMINISTRADOR)))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("/lotes/calendario")));
		mockMvc.perform(get("/alertas").session(iniciarSesion(Rol.COMPRADOR)))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("/lotes/calendario")));
	}

	@DisplayName("AC-M09.24 ◆ Mockito: una sola consulta agregada por mes, sin N+1")
	@Test
	void unaSolaConsultaAgregadaSinNplusUno() {
		LoteRepository repositorio = mock(LoteRepository.class);
		when(repositorio.contarVencimientosPorDia(any(), any()))
				.thenReturn(List.<Object[]>of(new Object[] { HOY, 2L }));

		Map<LocalDate, Long> conteos = CalendarioVencimientos.conteos(repositorio, YearMonth.from(HOY));

		verify(repositorio, times(1)).contarVencimientosPorDia(any(), any());
		verify(repositorio, never()).findVigentesPorFecha(any());
		assertThat(conteos.get(HOY)).isEqualTo(2L);
	}

	@DisplayName("AC-M09.21 y AC-M09.22 ◆ CSS accesible, modo oscuro, móvil e impresión")
	@Test
	void estilosAccesiblesYAdaptativos() throws Exception {
		String css = new ClassPathResource("static/css/bakerstock.css")
				.getContentAsString(StandardCharsets.UTF_8);

		assertThat(css).contains(".calendario-tabla")
				.contains("@media (max-width: 767.98px)")
				.contains("[data-tema=\"horno\"] .calendario")
				.contains("@media print")
				.contains("[data-tema=\"horno\"] .calendario-dia__boton")
				.contains("@media (prefers-reduced-motion: reduce)")
				.contains(".calendario-dia__boton");
	}

	private String html(String dia, Rol rol) throws Exception {
		MockHttpSession sesion = iniciarSesion(rol);
		return mockMvc.perform(get("/lotes/calendario")
				.param("mes", "2026-11")
				.param("dia", dia)
				.session(sesion))
				.andExpect(status().isOk())
				.andReturn().getResponse().getContentAsString();
	}

	private Usuario crearUsuario(Rol rol) {
		Usuario usuario = new Usuario();
		usuario.setNombre(rol.name());
		usuario.setCorreo(rol.name().toLowerCase() + "-" + UUID.randomUUID() + "@bakerstock.test");
		usuario.setContrasenaHash(encoder.encode(CLAVE));
		usuario.setRol(rol);
		usuario.setActivo(true);
		return usuarios.save(usuario);
	}

	private MockHttpSession iniciarSesion(Rol rol) throws Exception {
		org.springframework.test.web.servlet.MvcResult login = mockMvc.perform(
				formLogin().user(crearUsuario(rol).getCorreo()).password(CLAVE))
				.andReturn();
		return (MockHttpSession) login.getRequest().getSession(false);
	}

	private Insumo insumo(String nombre) {
		Insumo insumo = new Insumo();
		insumo.setNombre(nombre + "-" + UUID.randomUUID());
		insumo.setUnidadBase(UnidadBase.G);
		insumo.setCategoria(Categoria.HARINAS);
		insumo.setStockMinimo(BigDecimal.ONE);
		insumo.setActivo(true);
		return insumos.save(insumo);
	}

	private Proveedor proveedor(String nombre) {
		Proveedor proveedor = new Proveedor();
		proveedor.setNombre(nombre + "-" + UUID.randomUUID());
		proveedor.setNit("NIT-" + UUID.randomUUID());
		proveedor.setActivo(true);
		return proveedores.save(proveedor);
	}

	private Lote lote(Insumo insumo, Proveedor proveedor, String cantidad, LocalDate vencimiento, String numero) {
		Lote lote = new Lote();
		lote.setInsumo(insumo);
		lote.setProveedor(proveedor);
		lote.setNumeroLote(numero + "-" + UUID.randomUUID());
		lote.setCantidadInicial(new BigDecimal(cantidad));
		lote.setCantidadActual(new BigDecimal(cantidad));
		lote.setCostoUnitario(new BigDecimal("2.000"));
		lote.setFechaRecepcion(vencimiento.minusDays(45));
		lote.setFechaVencimiento(vencimiento);
		return lotes.save(lote);
	}
}
