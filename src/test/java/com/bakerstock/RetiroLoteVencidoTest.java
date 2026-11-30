package com.bakerstock;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import com.bakerstock.dominio.AccionAuditoria;
import com.bakerstock.dominio.EventoAuditoria;
import com.bakerstock.dominio.Insumo;
import com.bakerstock.dominio.Lote;
import com.bakerstock.dominio.MovimientoInventario;
import com.bakerstock.dominio.ResultadoAuditoria;
import com.bakerstock.dominio.Rol;
import com.bakerstock.dominio.TipoMovimiento;
import com.bakerstock.dominio.UnidadBase;
import com.bakerstock.dominio.Usuario;
import com.bakerstock.dominio.Categoria;
import com.bakerstock.repositorio.InsumoRepository;
import com.bakerstock.repositorio.LoteRepository;
import com.bakerstock.repositorio.MovimientoInventarioRepository;
import com.bakerstock.repositorio.UsuarioRepository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrlPattern;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class RetiroLoteVencidoTest {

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

	private MockHttpSession iniciarSesion(Rol rol) throws Exception {
		return iniciarSesion(crearUsuario(rol));
	}

	@BeforeEach
	void limpiarLotesYMovimientos() {
		movimientos.deleteAll();
		lotes.deleteAll();
	}

	private Insumo insumo(String nombre) {
		Insumo insumo = new Insumo();
		insumo.setNombre(nombre + "-" + UUID.randomUUID());
		insumo.setUnidadBase(UnidadBase.G);
		insumo.setCategoria(Categoria.HARINAS);
		insumo.setStockMinimo(new BigDecimal("1000"));
		insumo.setActivo(true);
		return insumos.save(insumo);
	}

	private Lote lote(Insumo insumo, String cantidad, LocalDate vencimiento) {
		Lote lote = new Lote();
		lote.setInsumo(insumo);
		lote.setNumeroLote("L-" + UUID.randomUUID());
		lote.setCantidadInicial(new BigDecimal(cantidad));
		lote.setCantidadActual(new BigDecimal(cantidad));
		lote.setCostoUnitario(new BigDecimal("2.00"));
		lote.setFechaRecepcion(LocalDate.now().minusDays(10));
		lote.setFechaVencimiento(vencimiento);
		return lotes.save(lote);
	}

	@Test
	@DisplayName("AC-013.1 un lote vencido de 500 g se retira con VENCIMIENTO: queda en 0 y crea el movimiento")
	void retiroCorrecto() throws Exception {
		String correoAlmacenista = crearUsuario(Rol.ALMACENISTA);
		Insumo insumo = insumo("Levadura");
		Lote loteVencido = lote(insumo, "500", LocalDate.now().minusDays(1));
		MockHttpSession sesion = iniciarSesion(correoAlmacenista);
		long movimientosAntes = movimientos.count();

		mockMvc.perform(get("/lotes/vencidos").session(sesion))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString(loteVencido.getNumeroLote())));

		mockMvc.perform(post("/lotes/" + loteVencido.getId() + "/retiro").session(sesion).with(csrf()))
				.andExpect(status().is3xxRedirection())
				.andExpect(redirectedUrlPattern("/lotes/vencidos*"));

		Lote loteActualizado = lotes.findById(loteVencido.getId()).orElseThrow();
		assertThat(loteActualizado.getCantidadActual()).isEqualByComparingTo("0");

		Insumo insumoActualizado = insumos.findWithLotesById(insumo.getId()).orElseThrow();
		assertThat(insumoActualizado.stockTotal()).isEqualByComparingTo("0");

		assertThat(movimientos.count()).isEqualTo(movimientosAntes + 1);
		MovimientoInventario movimiento = movimientos.findAll().get(movimientos.findAll().size() - 1);
		assertThat(movimiento.getTipo()).isEqualTo(TipoMovimiento.AJUSTE);
		assertThat(movimiento.getMotivo()).isEqualTo("RETIRO");
		assertThat(movimiento.getCantidad()).isEqualByComparingTo("500");
		assertThat(movimiento.getSaldoResultante()).isEqualByComparingTo("0");
		assertThat(movimiento.getReferencia()).contains("VENCIMIENTO");
	}

	@Test
	@DisplayName("REQ-BAK-013 un lote que vence hoy NO está vencido y no se puede retirar")
	void loteQueVenceHoyNoVencido() throws Exception {
		Insumo insumo = insumo("Levadura");
		Lote lote = lote(insumo, "500", LocalDate.now());
		MockHttpSession sesion = iniciarSesion(Rol.ALMACENISTA);

		assertThat(lote.estaVencido(LocalDate.now())).isFalse();

		mockMvc.perform(post("/lotes/" + lote.getId() + "/retiro").session(sesion).with(csrf()))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("vencido")));
		assertThat(lotes.findById(lote.getId()).orElseThrow().getCantidadActual()).isEqualByComparingTo("500");
	}

	@Test
	@DisplayName("REQ-BAK-013 un lote vigente se rechaza con mensaje claro")
	void loteVigente() throws Exception {
		Insumo insumo = insumo("Levadura");
		Lote lote = lote(insumo, "500", LocalDate.now().plusDays(10));
		MockHttpSession sesion = iniciarSesion(Rol.ALMACENISTA);

		mockMvc.perform(post("/lotes/" + lote.getId() + "/retiro").session(sesion).with(csrf()))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("vencido")));
	}

	@Test
	@DisplayName("REQ-BAK-013 un lote ya en 0 se rechaza con mensaje claro")
	void loteEnCero() throws Exception {
		Insumo insumo = insumo("Levadura");
		Lote lote = lote(insumo, "500", LocalDate.now().minusDays(1));
		lote.setCantidadActual(BigDecimal.ZERO);
		lotes.save(lote);
		MockHttpSession sesion = iniciarSesion(Rol.ALMACENISTA);

		mockMvc.perform(post("/lotes/" + lote.getId() + "/retiro").session(sesion).with(csrf()))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("cantidad")));
	}

	@Test
	@DisplayName("REQ-BAK-013 el retiro es transaccional: si falla, el lote no cambia")
	void transaccional() throws Exception {
		Insumo insumo = insumo("Levadura");
		Lote lote = lote(insumo, "500", LocalDate.now().minusDays(1));
		MockHttpSession sesion = iniciarSesion(Rol.ALMACENISTA);

		mockMvc.perform(post("/lotes/" + 999999 + "/retiro").session(sesion).with(csrf()))
				.andExpect(status().isNotFound());

		assertThat(lotes.findById(lote.getId()).orElseThrow().getCantidadActual()).isEqualByComparingTo("500");
	}

	@Test
	@DisplayName("REQ-BAK-013 tras el retiro, el saldo del último movimiento del kardex coincide con el stock actual")
	void saldoKardex() throws Exception {
		Insumo insumo = insumo("Levadura");
		lote(insumo, "500", LocalDate.now().minusDays(1));
		MockHttpSession sesion = iniciarSesion(Rol.ALMACENISTA);
		mockMvc.perform(get("/lotes/vencidos").session(sesion))
				.andExpect(status().isOk());

		Lote lote = lotes.findAll().stream()
				.filter(l -> l.getInsumo().getId().equals(insumo.getId()))
				.findFirst().orElseThrow();
		mockMvc.perform(post("/lotes/" + lote.getId() + "/retiro").session(sesion).with(csrf()))
				.andExpect(status().is3xxRedirection());

		Insumo insumoActualizado = insumos.findWithLotesById(insumo.getId()).orElseThrow();
		assertThat(insumoActualizado.stockTotal()).isEqualByComparingTo("0");

		MovimientoInventario ultimo = movimientos.findAll().stream()
				.filter(m -> m.getInsumo().getId().equals(insumo.getId()))
				.reduce((a, b) -> b).orElseThrow();
		assertThat(ultimo.getSaldoResultante()).isEqualByComparingTo("0");
	}

	@Test
	@DisplayName("REQ-BAK-013 los demás roles reciben 403")
	void rolesNoAutorizados() throws Exception {
		Insumo insumo = insumo("Levadura");
		Lote lote = lote(insumo, "500", LocalDate.now().minusDays(1));
		for (Rol rol : List.of(Rol.COMPRADOR, Rol.PANADERO, Rol.CAJERO)) {
			MockHttpSession sesion = iniciarSesion(rol);
			mockMvc.perform(get("/lotes/vencidos").session(sesion))
					.andExpect(status().isForbidden());
			mockMvc.perform(post("/lotes/" + lote.getId() + "/retiro").session(sesion).with(csrf()))
					.andExpect(status().isForbidden());
		}
		MockHttpSession sesionAdmin = iniciarSesion(Rol.ADMINISTRADOR);
		mockMvc.perform(get("/lotes/vencidos").session(sesionAdmin))
				.andExpect(status().isOk());
		mockMvc.perform(post("/lotes/" + lote.getId() + "/retiro").session(sesionAdmin).with(csrf()))
				.andExpect(status().isForbidden());
	}

	@Test
	@DisplayName("REQ-BAK-013 el Administrador consulta el listado, pero no retira")
	void administradorConsultaPeroNoRetira() throws Exception {
		Insumo insumo = insumo("Levadura");
		Lote lote = lote(insumo, "500", LocalDate.now().minusDays(1));
		MockHttpSession sesionAdmin = iniciarSesion(Rol.ADMINISTRADOR);
		mockMvc.perform(get("/lotes/vencidos").session(sesionAdmin))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString(lote.getNumeroLote())));
	}

	@Test
	@Order(1)
	@DisplayName("REQ-BAK-013 estado vacío amable si no hay lotes vencidos")
	void estadoVacio() throws Exception {
		MockHttpSession sesion = iniciarSesion(Rol.ALMACENISTA);
		mockMvc.perform(get("/lotes/vencidos").session(sesion))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("No hay lotes vencidos")));
	}
}