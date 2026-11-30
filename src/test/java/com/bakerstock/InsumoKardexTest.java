package com.bakerstock;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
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

import com.bakerstock.dominio.Insumo;
import com.bakerstock.dominio.Lote;
import com.bakerstock.dominio.MovimientoInventario;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class InsumoKardexTest {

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
				.andExpect(redirectedUrl("/"))
				.andReturn();
		return (MockHttpSession) login.getRequest().getSession(false);
	}

	private MockHttpSession iniciarSesion(Rol rol) throws Exception {
		return iniciarSesion(crearUsuario(rol));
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

	private Lote lote(Insumo insumo, String cantidad) {
		Lote lote = new Lote();
		lote.setInsumo(insumo);
		lote.setNumeroLote("L-" + UUID.randomUUID());
		lote.setCantidadInicial(new BigDecimal(cantidad));
		lote.setCantidadActual(new BigDecimal(cantidad));
		lote.setCostoUnitario(new BigDecimal("2.00"));
		lote.setFechaRecepcion(LocalDate.now());
		lote.setFechaVencimiento(LocalDate.now().plusDays(30));
		return lotes.save(lote);
	}

	private MovimientoInventario movimiento(Insumo insumo, Lote lote, TipoMovimiento tipo, String cantidad,
			String saldo, LocalDateTime fecha) {
		MovimientoInventario movimiento = new MovimientoInventario();
		movimiento.setInsumo(insumo);
		movimiento.setLote(lote);
		movimiento.setTipo(tipo);
		movimiento.setMotivo(tipo == TipoMovimiento.ENTRADA ? "RECEPCION" : "PRODUCCION");
		movimiento.setCantidad(new BigDecimal(cantidad));
		movimiento.setSaldoResultante(new BigDecimal(saldo));
		movimiento.setFecha(fecha);
		movimiento.setUsuario(usuarios.findAll().get(0));
		return movimientos.save(movimiento);
	}

	@Test
	@DisplayName("REQ-BAK-009 el Almacenista consulta el kardex de un insumo con sus movimientos")
	void kardexAlmacenista() throws Exception {
		Insumo insumo = insumo("Harina");
		Lote lote = lote(insumo, "5000");
		movimiento(insumo, lote, TipoMovimiento.ENTRADA, "5000", "5000", LocalDateTime.now().minusDays(2));
		movimiento(insumo, lote, TipoMovimiento.SALIDA, "1000", "4000", LocalDateTime.now().minusDays(1));

		MockHttpSession sesion = iniciarSesion(Rol.ALMACENISTA);
		mockMvc.perform(get("/insumos/{id}/kardex", insumo.getId()).session(sesion))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString(insumo.getNombre())))
				.andExpect(content().string(containsString("ENTRADA")))
				.andExpect(content().string(containsString("SALIDA")))
				.andExpect(content().string(containsString("5000")))
				.andExpect(content().string(containsString("4000")));
	}

	@Test
	@DisplayName("REQ-BAK-009 el Administrador consulta el kardex y ve el botón en el detalle del insumo")
	void kardexAdministrador() throws Exception {
		Insumo insumo = insumo("Harina");
		MockHttpSession sesion = iniciarSesion(Rol.ADMINISTRADOR);
		mockMvc.perform(get("/insumos/{id}", insumo.getId()).session(sesion))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("Ver kardex")));
		mockMvc.perform(get("/insumos/{id}/kardex", insumo.getId()).session(sesion))
				.andExpect(status().isOk());
	}

	@Test
	@DisplayName("REQ-BAK-009 el kardex muestra el saldo del último movimiento igual al stock actual")
	void saldoCuadra() throws Exception {
		Insumo insumo = insumo("Harina");
		Lote lote = lote(insumo, "5000");
		lote.setCantidadActual(new BigDecimal("4000"));
		lotes.save(lote);
		movimiento(insumo, lote, TipoMovimiento.ENTRADA, "5000", "5000", LocalDateTime.now().minusDays(2));
		movimiento(insumo, lote, TipoMovimiento.SALIDA, "1000", "4000", LocalDateTime.now().minusDays(1));

		MockHttpSession sesion = iniciarSesion(Rol.ALMACENISTA);
		String cuerpo = mockMvc.perform(get("/insumos/{id}/kardex", insumo.getId()).session(sesion))
				.andExpect(status().isOk())
				.andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);

		assertThat(cuerpo).contains("4000");
		Insumo insumoActualizado = insumos.findWithLotesById(insumo.getId()).orElseThrow();
		assertThat(insumoActualizado.stockTotal()).isEqualByComparingTo("4000");
	}

	@Test
	@DisplayName("REQ-BAK-009 el kardex filtra por tipo de movimiento")
	void filtroPorTipo() throws Exception {
		Insumo insumo = insumo("Harina");
		Lote lote = lote(insumo, "5000");
		movimiento(insumo, lote, TipoMovimiento.ENTRADA, "5000", "5000", LocalDateTime.now().minusDays(2));
		movimiento(insumo, lote, TipoMovimiento.SALIDA, "1000", "4000", LocalDateTime.now().minusDays(1));

		MockHttpSession sesion = iniciarSesion(Rol.ALMACENISTA);
		mockMvc.perform(get("/insumos/{id}/kardex", insumo.getId()).session(sesion).param("tipo", "SALIDA"))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("SALIDA")))
				.andExpect(content().string(org.hamcrest.Matchers.not(containsString("RECEPCION"))));
	}

	@Test
	@DisplayName("REQ-BAK-009 el kardex filtra por rango de fechas")
	void filtroPorFechas() throws Exception {
		Insumo insumo = insumo("Harina");
		Lote lote = lote(insumo, "5000");
		movimiento(insumo, lote, TipoMovimiento.ENTRADA, "5000", "5000", LocalDateTime.now().minusDays(10));
		movimiento(insumo, lote, TipoMovimiento.SALIDA, "1000", "4000", LocalDateTime.now().minusDays(1));

		MockHttpSession sesion = iniciarSesion(Rol.ALMACENISTA);
		String desde = LocalDate.now().minusDays(3).toString();
		String hasta = LocalDate.now().toString();
		mockMvc.perform(get("/insumos/{id}/kardex", insumo.getId()).session(sesion)
						.param("desde", desde).param("hasta", hasta))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("SALIDA")))
				.andExpect(content().string(org.hamcrest.Matchers.not(containsString("RECEPCION"))));
	}

	@Test
	@DisplayName("REQ-BAK-009 estado vacío amable si el insumo no tiene movimientos")
	void estadoVacio() throws Exception {
		Insumo insumo = insumo("Harina");
		MockHttpSession sesion = iniciarSesion(Rol.ALMACENISTA);
		mockMvc.perform(get("/insumos/{id}/kardex", insumo.getId()).session(sesion))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("No hay movimientos")));
	}

	@Test
	@DisplayName("REQ-BAK-009 los demás roles reciben 403 en el kardex")
	void rolesNoAutorizados() throws Exception {
		Insumo insumo = insumo("Harina");
		for (Rol rol : List.of(Rol.COMPRADOR, Rol.PANADERO, Rol.CAJERO)) {
			MockHttpSession sesion = iniciarSesion(rol);
			mockMvc.perform(get("/insumos/{id}/kardex", insumo.getId()).session(sesion))
					.andExpect(status().isForbidden());
		}
	}

	@Test
	@DisplayName("REQ-BAK-009 el botón Ver kardex no se muestra a Comprador, Panadero ni Cajero")
	void botonKardexPorRol() throws Exception {
		Insumo insumo = insumo("Harina");
		for (Rol rol : List.of(Rol.COMPRADOR, Rol.PANADERO)) {
			MockHttpSession sesion = iniciarSesion(rol);
			mockMvc.perform(get("/insumos/{id}", insumo.getId()).session(sesion))
					.andExpect(status().isOk())
					.andExpect(content().string(org.hamcrest.Matchers.not(containsString("Ver kardex"))));
		}
		MockHttpSession sesionCajero = iniciarSesion(Rol.CAJERO);
		mockMvc.perform(get("/insumos/{id}", insumo.getId()).session(sesionCajero))
				.andExpect(status().isForbidden());
	}
}