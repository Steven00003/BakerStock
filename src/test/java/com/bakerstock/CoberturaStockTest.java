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
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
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
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;

import com.bakerstock.dominio.Categoria;
import com.bakerstock.dominio.Insumo;
import com.bakerstock.dominio.Lote;
import com.bakerstock.dominio.MovimientoInventario;
import com.bakerstock.dominio.Rol;
import com.bakerstock.dominio.TipoMovimiento;
import com.bakerstock.dominio.UnidadBase;
import com.bakerstock.dominio.Usuario;
import com.bakerstock.repositorio.InsumoRepository;
import com.bakerstock.repositorio.LoteRepository;
import com.bakerstock.repositorio.MovimientoInventarioRepository;
import com.bakerstock.repositorio.UsuarioRepository;
import com.bakerstock.web.CoberturaStock;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class CoberturaStockTest {

	private static final String CLAVE = "ClaveSegura1*";
	private static final ZoneId ZONA = ZoneId.of("America/Bogota");
	private static final LocalDate HOY = LocalDate.of(2026, 11, 30);
	private static final Instant INSTANTE = Instant.parse("2026-11-30T12:00:00Z");
	private static final String SIN_CONSUMO = "Sin consumo reciente";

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
	private MovimientoInventarioRepository movimientos;

	@Autowired
	private PasswordEncoder encoder;

	private Usuario usuarioMovimientos;

	@BeforeEach
	void preparar() {
		Mockito.when(clock.instant()).thenReturn(INSTANTE);
		Mockito.when(clock.getZone()).thenReturn(ZONA);
		movimientos.deleteAll();
		lotes.deleteAll();
		usuarioMovimientos = crearUsuario(Rol.ADMINISTRADOR);
	}

	@DisplayName("AC-M07.1 cobertura con consumo conocido en listado, detalle y alertas")
	@Test
	void coberturaConConsumoConocido() throws Exception {
		Insumo insumo = insumo("Harina cobertura 9", "10000");
		lote(insumo, "9000");
		consumo(insumo, "30000", HOY.minusDays(15).atTime(10, 0));
		MockHttpSession sesion = iniciarSesion(Rol.COMPRADOR);

		mockMvc.perform(get("/insumos").session(sesion))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("Alcanza para ~9 días")))
				.andExpect(content().string(containsString("chip--ambar")));
		mockMvc.perform(get("/insumos/" + insumo.getId()).session(sesion))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("Alcanza para ~9 días")))
				.andExpect(content().string(containsString("chip--ambar")));
		mockMvc.perform(get("/alertas").session(sesion))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("Alcanza para ~9 días")))
				.andExpect(content().string(containsString("chip--ambar")));
	}

	@DisplayName("AC-M07.4 ◆ sin consumo reciente no se calcula la cobertura")
	@Test
	void sinConsumoReciente() throws Exception {
		Insumo insumo = insumo("Azúcar sin consumo", "5000");
		lote(insumo, "5000");
		MockHttpSession sesion = iniciarSesion(Rol.ALMACENISTA);

		mockMvc.perform(get("/insumos").session(sesion))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString(SIN_CONSUMO)))
				.andExpect(content().string(not(containsString("Alcanza para"))));
		mockMvc.perform(get("/insumos/" + insumo.getId()).session(sesion))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString(SIN_CONSUMO)));
	}

	@DisplayName("AC-M07.11 ◆ stock utilizable 0 muestra Alcanza para ~0 días en rojo")
	@Test
	void stockCeroConConsumoReciente() throws Exception {
		Insumo insumo = insumo("Sal sin stock", "0");
		lote(insumo, "0");
		consumo(insumo, "30000", HOY.atTime(9, 0));
		MockHttpSession sesion = iniciarSesion(Rol.ADMINISTRADOR);

		mockMvc.perform(get("/insumos/" + insumo.getId()).session(sesion))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("Alcanza para ~0 días")))
				.andExpect(content().string(containsString("chip--rojo")));
	}

	@DisplayName("AC-M07.2 y AC-M07.3 ◆ umbrales exactos 7 y 14 días")
	@Test
	void umbralesExactos() throws Exception {
		Insumo siete = insumo("Harina 7 días", "7000");
		lote(siete, "7000");
		consumo(siete, "30000", HOY.atTime(8, 0));
		Insumo catorce = insumo("Harina 14 días", "14000");
		lote(catorce, "14000");
		consumo(catorce, "30000", HOY.atTime(8, 0));
		MockHttpSession sesion = iniciarSesion(Rol.ADMINISTRADOR);

		mockMvc.perform(get("/insumos/" + siete.getId()).session(sesion))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("Alcanza para ~7 días")))
				.andExpect(content().string(containsString("chip--ambar")));
		mockMvc.perform(get("/insumos/" + catorce.getId()).session(sesion))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("Alcanza para ~14 días")))
				.andExpect(content().string(containsString("chip--verde")));
	}

	@DisplayName("AC-M07.12 y AC-M07.13 ◆ redondeo hacia abajo y consumo de 31 días atrás no cuenta")
	@Test
	void consumoFueraDeVentanaYRedondeo() throws Exception {
		Insumo fuera = insumo("Mantequilla 31 días", "9000");
		lote(fuera, "9000");
		consumo(fuera, "30000", HOY.minusDays(31).atTime(10, 0));
		Insumo dentro = insumo("Mantequilla 6,9 días", "6900");
		lote(dentro, "6900");
		consumo(dentro, "30000", HOY.atTime(10, 0));
		MockHttpSession sesion = iniciarSesion(Rol.ADMINISTRADOR);

		mockMvc.perform(get("/insumos/" + fuera.getId()).session(sesion))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString(SIN_CONSUMO)));
		mockMvc.perform(get("/insumos/" + dentro.getId()).session(sesion))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("Alcanza para ~6 días")))
				.andExpect(content().string(containsString("chip--rojo")));
	}

	@DisplayName("AC-M07.5 ◆ ajustes y retiros no cuentan como consumo")
	@Test
	void ajustesYRetirosNoCuentan() throws Exception {
		Insumo insumo = insumo("Cacao ajustado", "5000");
		lote(insumo, "5000");
		movimiento(insumo, TipoMovimiento.SALIDA, "AJUSTE", "8000", HOY.atTime(11, 0));
		movimiento(insumo, TipoMovimiento.AJUSTE, "RETIRO", "7000", HOY.atTime(12, 0));
		MockHttpSession sesion = iniciarSesion(Rol.PANADERO);

		mockMvc.perform(get("/insumos/" + insumo.getId()).session(sesion))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString(SIN_CONSUMO)))
				.andExpect(content().string(not(containsString("Alcanza para"))));
	}

	@DisplayName("AC-M07.9 Administrador, Comprador, Almacenista y Panadero ven cobertura; el Cajero no ve nada")
	@Test
	void accesoPorRol() throws Exception {
		Insumo insumo = insumo("Harina roles", "10000");
		lote(insumo, "9000");
		consumo(insumo, "30000", HOY.atTime(9, 0));

		for (Rol rol : List.of(Rol.ADMINISTRADOR, Rol.COMPRADOR, Rol.ALMACENISTA, Rol.PANADERO)) {
			MockHttpSession sesion = iniciarSesion(rol);
			mockMvc.perform(get("/insumos").session(sesion))
					.andExpect(status().isOk())
					.andExpect(content().string(containsString("Alcanza para ~9 días")));
			mockMvc.perform(get("/insumos/" + insumo.getId()).session(sesion))
					.andExpect(status().isOk())
					.andExpect(content().string(containsString("Alcanza para ~9 días")));
			mockMvc.perform(get("/alertas").session(sesion))
					.andExpect(status().isOk())
					.andExpect(content().string(containsString("Alcanza para ~9 días")));
		}

		MockHttpSession cajero = iniciarSesion(Rol.CAJERO);
		mockMvc.perform(get("/insumos").session(cajero)).andExpect(status().isForbidden());
		mockMvc.perform(get("/insumos/" + insumo.getId()).session(cajero)).andExpect(status().isForbidden());
		mockMvc.perform(get("/alertas").session(cajero))
				.andExpect(status().isOk())
				.andExpect(content().string(not(containsString("Alcanza para"))))
				.andExpect(content().string(not(containsString(insumo.getNombre()))));
	}

	@DisplayName("AC-M07.10 ◆ Mockito: una sola consulta agregada y ninguna carga de movimientos por insumo")
	@Test
	void consultaAgregadaUnicaSinNplusUno() {
		MovimientoInventarioRepository repositorio = mock(MovimientoInventarioRepository.class);
		when(repositorio.sumConsumoProduccionPorInsumo(any(), any(), any(), any()))
				.thenReturn(List.<Object[]>of(new Object[] { 1L, new BigDecimal("30000") }));

		Insumo insumo = new Insumo();
		ReflectionTestUtils.setField(insumo, "id", 1L);
		insumo.setUnidadBase(UnidadBase.G);
		Lote lote = new Lote();
		lote.setCantidadActual(new BigDecimal("9000"));
		lote.setFechaVencimiento(HOY.plusDays(30));
		insumo.getLotes().add(lote);

		Map<Long, CoberturaStock.Cobertura> coberturas = CoberturaStock.calcular(
				List.of(insumo), repositorio, HOY, 7, 14);

		verify(repositorio, times(1)).sumConsumoProduccionPorInsumo(any(), any(), any(), any());
		verify(repositorio, never()).findByInsumoOrderByFechaAscIdAsc(any());
		assertThat(coberturas.get(1L).getTexto()).isEqualTo("Alcanza para ~9 días");
		assertThat(coberturas.get(1L).getClaseChip()).isEqualTo("chip--ambar");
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

	private Insumo insumo(String nombre, String stockMinimo) {
		Insumo insumo = new Insumo();
		insumo.setNombre(nombre + "-" + UUID.randomUUID());
		insumo.setUnidadBase(UnidadBase.G);
		insumo.setCategoria(Categoria.HARINAS);
		insumo.setStockMinimo(new BigDecimal(stockMinimo));
		insumo.setActivo(true);
		return insumos.save(insumo);
	}

	private Lote lote(Insumo insumo, String cantidad) {
		Lote lote = new Lote();
		lote.setInsumo(insumo);
		lote.setNumeroLote("L-" + UUID.randomUUID());
		lote.setCantidadInicial(new BigDecimal(cantidad));
		lote.setCantidadActual(new BigDecimal(cantidad));
		lote.setCostoUnitario(new BigDecimal("2.000"));
		lote.setFechaRecepcion(HOY.minusDays(60));
		lote.setFechaVencimiento(HOY.plusDays(30));
		return lotes.save(lote);
	}

	private void consumo(Insumo insumo, String cantidad, LocalDateTime fecha) {
		movimiento(insumo, TipoMovimiento.SALIDA, "PRODUCCION", cantidad, fecha);
	}

	private void movimiento(Insumo insumo, TipoMovimiento tipo, String motivo, String cantidad, LocalDateTime fecha) {
		MovimientoInventario movimiento = new MovimientoInventario();
		movimiento.setInsumo(insumo);
		movimiento.setTipo(tipo);
		movimiento.setMotivo(motivo);
		movimiento.setCantidad(new BigDecimal(cantidad));
		movimiento.setSaldoResultante(BigDecimal.ZERO);
		movimiento.setFecha(fecha);
		movimiento.setReferencia("PRODUCCION:1");
		movimiento.setUsuario(usuarioMovimientos);
		movimientos.save(movimiento);
	}
}
