package com.bakerstock;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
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
import com.bakerstock.dominio.Producto;
import com.bakerstock.dominio.Receta;
import com.bakerstock.dominio.RecetaInsumo;
import com.bakerstock.dominio.Rol;
import com.bakerstock.dominio.UnidadBase;
import com.bakerstock.dominio.Usuario;
import com.bakerstock.dominio.Venta;
import com.bakerstock.repositorio.InsumoRepository;
import com.bakerstock.repositorio.LoteRepository;
import com.bakerstock.repositorio.ProductoRepository;
import com.bakerstock.repositorio.RecetaRepository;
import com.bakerstock.repositorio.UsuarioRepository;
import com.bakerstock.repositorio.VentaRepository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ZonaHorariaTest {

	private static final String CLAVE = "ClaveSegura1*";
	private static final LocalDate FECHA_FIJA = LocalDate.of(2026, 11, 21);
	private static final Clock RELOJ_FIJO = Clock.fixed(
			Instant.parse("2026-11-22T04:30:00Z"), ZoneId.of("America/Bogota"));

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
	private RecetaRepository recetas;

	@Autowired
	private ProductoRepository productos;

	@Autowired
	private VentaRepository ventas;

	@Autowired
	private PasswordEncoder encoder;

	@BeforeEach
	void fijarReloj() {
		ventas.deleteAll();
		Mockito.when(clock.instant()).thenReturn(RELOJ_FIJO.instant());
		Mockito.when(clock.getZone()).thenReturn(RELOJ_FIJO.getZone());
	}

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
		org.springframework.test.web.servlet.MvcResult login = mockMvc.perform(formLogin().user(correo).password(CLAVE))
				.andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl("/"))
				.andReturn();
		return (MockHttpSession) login.getRequest().getSession(false);
	}

	private Insumo insumo() {
		Insumo insumo = new Insumo();
		insumo.setNombre("Harina-" + UUID.randomUUID());
		insumo.setUnidadBase(UnidadBase.G);
		insumo.setCategoria(Categoria.HARINAS);
		insumo.setStockMinimo(new BigDecimal("1000"));
		insumo.setActivo(true);
		return insumos.save(insumo);
	}

	private Producto producto() {
		Insumo insumo = insumo();
		Receta receta = new Receta();
		receta.setNombre("Pan-" + UUID.randomUUID());
		receta.setRendimiento(new BigDecimal("10"));
		receta.setUnidadRendimiento("unidades");
		RecetaInsumo ri = new RecetaInsumo();
		ri.setReceta(receta);
		ri.setInsumo(insumo);
		ri.setCantidad(new BigDecimal("1000"));
		receta.getInsumos().add(ri);
		receta = recetas.save(receta);

		Producto producto = new Producto();
		producto.setNombre("Producto-" + UUID.randomUUID());
		producto.setPrecioVenta(new BigDecimal("1000"));
		producto.setStock(new BigDecimal("10"));
		producto.setReceta(receta);
		return productos.save(producto);
	}

	@Test
	@DisplayName("AC zona horaria: lote que vence el 24 sigue en alertas por vencer (faltan 3 dias)")
	void loteVenceEnTresDiasEnAlertas() throws Exception {
		String correo = crearUsuario(Rol.ADMINISTRADOR);
		MockHttpSession sesion = iniciarSesion(correo);
		Insumo insumo = insumo();
		Lote lote = new Lote();
		lote.setInsumo(insumo);
		lote.setNumeroLote("L-" + UUID.randomUUID());
		lote.setCantidadInicial(new BigDecimal("5"));
		lote.setCantidadActual(new BigDecimal("5"));
		lote.setCostoUnitario(new BigDecimal("1"));
		lote.setFechaRecepcion(FECHA_FIJA);
		lote.setFechaVencimiento(FECHA_FIJA.plusDays(3));
		lotes.save(lote);

		mockMvc.perform(get("/alertas").session(sesion))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString(lote.getNumeroLote())))
				.andExpect(content().string(containsString("3")));
	}

	@Test
	@DisplayName("AC zona horaria: lote que vence hoy se evalua con el dia 21")
	void loteVenceHoyEnAlertas() throws Exception {
		String correo = crearUsuario(Rol.ADMINISTRADOR);
		MockHttpSession sesion = iniciarSesion(correo);
		Insumo insumo = insumo();
		Lote lote = new Lote();
		lote.setInsumo(insumo);
		lote.setNumeroLote("L-" + UUID.randomUUID());
		lote.setCantidadInicial(new BigDecimal("5"));
		lote.setCantidadActual(new BigDecimal("5"));
		lote.setCostoUnitario(new BigDecimal("1"));
		lote.setFechaRecepcion(FECHA_FIJA);
		lote.setFechaVencimiento(FECHA_FIJA);
		lotes.save(lote);

		mockMvc.perform(get("/alertas").session(sesion))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString(lote.getNumeroLote())))
				.andExpect(content().string(containsString("0")));
	}

	@Test
	@DisplayName("AC zona horaria: venta hecha a las 23:30 cuenta como del 21")
	void ventaCuentaComoDia21() throws Exception {
		String correo = crearUsuario(Rol.CAJERO);
		MockHttpSession sesion = iniciarSesion(correo);
		Producto producto = producto();

		mockMvc.perform(post("/ventas/nueva").session(sesion)
				.with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf())
				.param("lineas[0].productoId", String.valueOf(producto.getId()))
				.param("lineas[0].cantidad", "1")
				.param("descuentoPorcentaje", "0"))
				.andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().is3xxRedirection());

		Venta venta = ventas.findAllByOrderByFechaDescIdDesc().get(0);
		assertThat(venta.getFecha()).isEqualTo(FECHA_FIJA);
	}
}
