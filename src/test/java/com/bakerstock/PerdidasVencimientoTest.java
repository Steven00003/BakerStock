package com.bakerstock;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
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
import com.bakerstock.web.PerdidasVencimiento;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class PerdidasVencimientoTest {

	private static final String CLAVE = "ClaveSegura1*";
	private static final ZoneId ZONA = ZoneId.of("America/Bogota");
	private static final Instant NOVIEMBRE = Instant.parse("2026-11-15T12:00:00Z");
	private static final String SIN_RETIROS = "Sin retiros este mes";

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
		fijarReloj(NOVIEMBRE);
		movimientos.deleteAll();
		lotes.deleteAll();
		usuarioMovimientos = crearUsuario(Rol.ALMACENISTA);
	}

	@DisplayName("AC-M07.6 dos lotes con distinto costo suman $24.000 y 2 lotes")
	@Test
	void perdidasConDosLotesDeDistintoCosto() throws Exception {
		Insumo insumo = insumo("Harina perdidas");
		Lote primero = lote(insumo, "5000", "3.20");
		Lote segundo = lote(insumo, "2000", "4.00");
		retiro(primero, "5000", LocalDate.of(2026, 11, 10).atTime(9, 0));
		retiro(segundo, "2000", LocalDate.of(2026, 11, 12).atTime(9, 0));
		MockHttpSession sesion = iniciarSesion(Rol.ADMINISTRADOR);

		mockMvc.perform(get("/").session(sesion))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("Pérdidas por vencimiento")))
				.andExpect(content().string(containsString("$24.000")))
				.andExpect(content().string(containsString("2 lotes")))
				.andExpect(content().string(containsString("/lotes/vencidos")));
	}

	@DisplayName("AC-M07.7 ◆ mes sin retiros muestra 0, 0 lotes y mensaje amable")
	@Test
	void mesSinRetiros() throws Exception {
		MockHttpSession sesion = iniciarSesion(Rol.ADMINISTRADOR);

		mockMvc.perform(get("/").session(sesion))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("Pérdidas por vencimiento")))
				.andExpect(content().string(containsString("$0")))
				.andExpect(content().string(containsString("0 lotes")))
				.andExpect(content().string(containsString(SIN_RETIROS)));
	}

	@DisplayName("AC-M07.8 ◆ retiro el último día del mes anterior no cuenta")
	@Test
	void retiroDelMesAnteriorNoCuenta() throws Exception {
		fijarReloj(Instant.parse("2026-11-01T12:00:00Z"));
		Insumo insumo = insumo("Levadura anterior");
		Lote lote = lote(insumo, "1000", "2.00");
		retiro(lote, "1000", LocalDate.of(2026, 10, 31).atTime(23, 30));
		MockHttpSession sesion = iniciarSesion(Rol.ADMINISTRADOR);

		mockMvc.perform(get("/").session(sesion))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("$0")))
				.andExpect(content().string(containsString("0 lotes")))
				.andExpect(content().string(containsString(SIN_RETIROS)));
	}

	@DisplayName("AC-M07.16 ◆ cambio de mes con Clock fijo: solo cuenta el mes actual")
	@Test
	void cambioDeMesConRelojFijo() throws Exception {
		Insumo insumo = insumo("Harina cambio de mes");
		Lote lote = lote(insumo, "1000", "3.00");
		retiro(lote, "1000", LocalDate.of(2026, 11, 20).atTime(10, 0));
		MockHttpSession sesion = iniciarSesion(Rol.ALMACENISTA);

		mockMvc.perform(get("/").session(sesion))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("$3.000")))
				.andExpect(content().string(containsString("1 lote")));

		fijarReloj(Instant.parse("2026-12-01T12:00:00Z"));
		mockMvc.perform(get("/").session(sesion))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString(SIN_RETIROS)))
				.andExpect(content().string(containsString("0 lotes")));
	}

	@DisplayName("AC-M07.15 solo Administrador y Almacenista ven pérdidas; el Cajero no ve insumos")
	@Test
	void accesoPorRol() throws Exception {
		Insumo insumo = insumo("Harina roles perdidas");
		Lote lote = lote(insumo, "1000", "2.00");
		retiro(lote, "1000", LocalDate.of(2026, 11, 14).atTime(10, 0));

		for (Rol rol : List.of(Rol.ADMINISTRADOR, Rol.ALMACENISTA)) {
			mockMvc.perform(get("/").session(iniciarSesion(rol)))
					.andExpect(status().isOk())
					.andExpect(content().string(containsString("Pérdidas por vencimiento")))
					.andExpect(content().string(containsString("$2.000")))
					.andExpect(content().string(containsString("/lotes/vencidos")));
		}
		for (Rol rol : List.of(Rol.COMPRADOR, Rol.PANADERO, Rol.CAJERO)) {
			mockMvc.perform(get("/").session(iniciarSesion(rol)))
					.andExpect(status().isOk())
					.andExpect(content().string(not(containsString("Pérdidas por vencimiento"))));
		}
		mockMvc.perform(get("/insumos").session(iniciarSesion(Rol.CAJERO)))
				.andExpect(status().isForbidden());
	}

	@DisplayName("AC-M07.10 ◆ Mockito: una sola consulta agregada de pérdidas del mes")
	@Test
	void consultaAgregadaUnica() {
		MovimientoInventarioRepository repositorio = mock(MovimientoInventarioRepository.class);
		when(repositorio.sumPerdidasPorVencimiento(any(), any(), any(), any()))
				.thenReturn(new Object[] { new BigDecimal("24000"), 2L });

		PerdidasVencimiento.Perdida perdida = PerdidasVencimiento.calcular(
				repositorio, LocalDate.of(2026, 11, 1), LocalDate.of(2026, 12, 1));

		verify(repositorio, times(1)).sumPerdidasPorVencimiento(any(), any(), any(), any());
		assertThat(perdida.getImporte()).isEqualByComparingTo("24000");
		assertThat(perdida.getLotes()).isEqualTo(2);
		assertThat(perdida.isSinRetiros()).isFalse();
	}

	private void fijarReloj(Instant instante) {
		Mockito.when(clock.instant()).thenReturn(instante);
		Mockito.when(clock.getZone()).thenReturn(ZONA);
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

	private Lote lote(Insumo insumo, String cantidad, String costo) {
		Lote lote = new Lote();
		lote.setInsumo(insumo);
		lote.setNumeroLote("L-" + UUID.randomUUID());
		lote.setCantidadInicial(new BigDecimal(cantidad));
		lote.setCantidadActual(new BigDecimal(cantidad));
		lote.setCostoUnitario(new BigDecimal(costo));
		lote.setFechaRecepcion(LocalDate.of(2026, 11, 1));
		lote.setFechaVencimiento(LocalDate.of(2026, 12, 31));
		return lotes.save(lote);
	}

	private void retiro(Lote lote, String cantidad, LocalDateTime fecha) {
		MovimientoInventario movimiento = new MovimientoInventario();
		movimiento.setInsumo(lote.getInsumo());
		movimiento.setLote(lote);
		movimiento.setTipo(TipoMovimiento.AJUSTE);
		movimiento.setMotivo("RETIRO");
		movimiento.setCantidad(new BigDecimal(cantidad));
		movimiento.setSaldoResultante(BigDecimal.ZERO);
		movimiento.setFecha(fecha);
		movimiento.setReferencia("CAUSA:VENCIMIENTO");
		movimiento.setUsuario(usuarioMovimientos);
		movimientos.save(movimiento);
	}
}
