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

import com.bakerstock.dominio.Insumo;
import com.bakerstock.dominio.Lote;
import com.bakerstock.dominio.Producto;
import com.bakerstock.dominio.Receta;
import com.bakerstock.dominio.RecetaInsumo;
import com.bakerstock.dominio.Rol;
import com.bakerstock.dominio.UnidadBase;
import com.bakerstock.dominio.Usuario;
import com.bakerstock.dominio.Categoria;
import com.bakerstock.repositorio.InsumoRepository;
import com.bakerstock.repositorio.LoteRepository;
import com.bakerstock.repositorio.ProductoRepository;
import com.bakerstock.repositorio.RecetaRepository;
import com.bakerstock.repositorio.UsuarioRepository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AlertasTest {

	private static final String CLAVE = "ClaveSegura1*";
	private static final LocalDate HOY = LocalDate.now();

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private UsuarioRepository usuarios;

	@Autowired
	private InsumoRepository insumos;

	@Autowired
	private LoteRepository lotes;

	@Autowired
	private ProductoRepository productos;

	@Autowired
	private RecetaRepository recetas;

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
		productos.deleteAll();
		recetas.deleteAll();
		lotes.deleteAll();
		insumos.deleteAll();
	}

	private Insumo insumo(String nombre, BigDecimal minimo) {
		Insumo insumo = new Insumo();
		insumo.setNombre(nombre + "-" + UUID.randomUUID());
		insumo.setUnidadBase(UnidadBase.G);
		insumo.setCategoria(Categoria.HARINAS);
		insumo.setStockMinimo(minimo);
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

	private Producto producto(String nombre, BigDecimal stock) {
		Insumo insumo = insumo(nombre + "-insumo", new BigDecimal("1000"));
		Receta receta = new Receta();
		receta.setNombre(nombre + "-receta-" + UUID.randomUUID());
		receta.setRendimiento(new BigDecimal("10"));
		receta.setUnidadRendimiento("unidades");
		RecetaInsumo ri = new RecetaInsumo();
		ri.setReceta(receta);
		ri.setInsumo(insumo);
		ri.setCantidad(new BigDecimal("1000"));
		receta.getInsumos().add(ri);
		Producto producto = new Producto();
		producto.setNombre(nombre);
		producto.setPrecioVenta(new BigDecimal("2000"));
		producto.setStock(stock);
		producto.setReceta(receta);
		receta.setProducto(producto);
		recetas.save(receta);
		return productos.findByReceta(receta).orElseThrow();
	}

	@Test
	@DisplayName("AC-006.1 insumo con stock mínimo 5000 y stock total 5000 aparece en alertas")
	void stockBajoExacto() throws Exception {
		Insumo insumo = insumo("Harina", new BigDecimal("5000"));
		lote(insumo, "5000", HOY.plusDays(30));
		MockHttpSession sesion = iniciarSesion(Rol.ALMACENISTA);

		mockMvc.perform(get("/alertas").session(sesion))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString(insumo.getNombre())));
	}

	@Test
	@DisplayName("AC-006.2 insumo con stock mínimo 5000 y stock total 5001 no aparece")
	void stockBajoPorEncima() throws Exception {
		Insumo insumo = insumo("Harina", new BigDecimal("5000"));
		lote(insumo, "5001", HOY.plusDays(30));
		MockHttpSession sesion = iniciarSesion(Rol.ALMACENISTA);

		mockMvc.perform(get("/alertas").session(sesion))
				.andExpect(status().isOk())
				.andExpect(content().string(not(containsString(insumo.getNombre()))));
	}

	@Test
	@DisplayName("HU-16 un insumo sin lotes aparece en alertas si su mínimo es mayor que 0")
	void sinLotesStockBajo() throws Exception {
		Insumo insumo = insumo("Harina", new BigDecimal("1000"));
		MockHttpSession sesion = iniciarSesion(Rol.ALMACENISTA);

		mockMvc.perform(get("/alertas").session(sesion))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString(insumo.getNombre())));
	}

	@Test
	@DisplayName("HU-16 un insumo cuyo lote está vencido aparece por stock bajo")
	void stockBajoPorLoteVencido() throws Exception {
		Insumo insumo = insumo("Harina", new BigDecimal("1000"));
		lote(insumo, "5000", HOY.minusDays(1));
		MockHttpSession sesion = iniciarSesion(Rol.ALMACENISTA);

		mockMvc.perform(get("/alertas").session(sesion))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString(insumo.getNombre())));
	}

	@Test
	@DisplayName("AC-007.1 un lote que vence en 3 días aparece en alertas")
	void venceEnTresDias() throws Exception {
		Insumo insumo = insumo("Harina", new BigDecimal("1000"));
		Lote lote = lote(insumo, "1000", HOY.plusDays(3));
		MockHttpSession sesion = iniciarSesion(Rol.ALMACENISTA);

		mockMvc.perform(get("/alertas").session(sesion))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString(lote.getNumeroLote())));
	}

	@Test
	@DisplayName("AC-007.2 un lote que vence en 4 días no aparece")
	void venceEnCuatroDias() throws Exception {
		Insumo insumo = insumo("Harina", new BigDecimal("1000"));
		Lote lote = lote(insumo, "1000", HOY.plusDays(4));
		MockHttpSession sesion = iniciarSesion(Rol.ALMACENISTA);

		mockMvc.perform(get("/alertas").session(sesion))
				.andExpect(status().isOk())
				.andExpect(content().string(not(containsString(lote.getNumeroLote()))));
	}

	@Test
	@DisplayName("HU-16 un lote que vence hoy aparece en alertas por vencer, no en vencidos")
	void venceHoy() throws Exception {
		Insumo insumo = insumo("Harina", new BigDecimal("1000"));
		Lote lote = lote(insumo, "1000", HOY);
		MockHttpSession sesion = iniciarSesion(Rol.ALMACENISTA);

		mockMvc.perform(get("/alertas").session(sesion))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString(lote.getNumeroLote())));
	}

	@Test
	@DisplayName("HU-16 el Cajero solo ve productos terminados con stock 0 o menor o igual a 5")
	void alertasCajero() throws Exception {
		Producto agotado = producto("Pan agotado", new BigDecimal("0"));
		Producto bajo = producto("Pan bajo", new BigDecimal("5"));
		Producto ok = producto("Pan ok", new BigDecimal("10"));
		Insumo insumo = insumo("Harina", new BigDecimal("1000"));
		lote(insumo, "5000", HOY.plusDays(30));

		MockHttpSession sesion = iniciarSesion(Rol.CAJERO);
		String cuerpo = mockMvc.perform(get("/alertas").session(sesion))
				.andExpect(status().isOk())
				.andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);

		assertThat(cuerpo).contains(agotado.getNombre());
		assertThat(cuerpo).contains(bajo.getNombre());
		assertThat(cuerpo).doesNotContain(ok.getNombre());
		assertThat(cuerpo).doesNotContain(insumo.getNombre());
	}

	@Test
	@DisplayName("HU-16 todos los roles autenticados pueden consultar /alertas")
	void accesoAlertas() throws Exception {
		for (Rol rol : List.of(Rol.ADMINISTRADOR, Rol.COMPRADOR, Rol.ALMACENISTA, Rol.PANADERO, Rol.CAJERO)) {
			MockHttpSession sesion = iniciarSesion(rol);
			mockMvc.perform(get("/alertas").session(sesion))
					.andExpect(status().isOk());
		}
	}

	@Test
	@DisplayName("HU-16 estado vacío amable si no hay alertas")
	void estadoVacio() throws Exception {
		MockHttpSession sesion = iniciarSesion(Rol.ALMACENISTA);
		mockMvc.perform(get("/alertas").session(sesion))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("No hay alertas")));
	}
}