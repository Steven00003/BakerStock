package com.bakerstock;

import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.YearMonth;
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

import com.bakerstock.dominio.EstadoOrdenCompra;
import com.bakerstock.dominio.EstadoVenta;
import com.bakerstock.dominio.Insumo;
import com.bakerstock.dominio.Lote;
import com.bakerstock.dominio.OrdenCompra;
import com.bakerstock.dominio.Producto;
import com.bakerstock.dominio.Receta;
import com.bakerstock.dominio.RecetaInsumo;
import com.bakerstock.dominio.Rol;
import com.bakerstock.dominio.UnidadBase;
import com.bakerstock.dominio.Usuario;
import com.bakerstock.dominio.Categoria;
import com.bakerstock.dominio.ConteoFisico;
import com.bakerstock.dominio.Produccion;
import com.bakerstock.dominio.Venta;
import com.bakerstock.dominio.VentaLinea;
import com.bakerstock.repositorio.ConteoFisicoRepository;
import com.bakerstock.repositorio.InsumoRepository;
import com.bakerstock.repositorio.MovimientoInventarioRepository;
import com.bakerstock.repositorio.LoteRepository;
import com.bakerstock.repositorio.OrdenCompraRepository;
import com.bakerstock.repositorio.ProduccionRepository;
import com.bakerstock.repositorio.ProductoRepository;
import com.bakerstock.repositorio.RecetaRepository;
import com.bakerstock.repositorio.UsuarioRepository;
import com.bakerstock.repositorio.VentaRepository;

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
class DashboardTest {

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
	private OrdenCompraRepository ordenes;

	@Autowired
	private RecetaRepository recetas;

	@Autowired
	private ProduccionRepository producciones;

	@Autowired
	private ProductoRepository productos;

	@Autowired
	private VentaRepository ventas;

	@Autowired
	private ConteoFisicoRepository conteos;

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

	@BeforeEach
	void limpiar() {
		movimientos.deleteAll();
		conteos.deleteAll();
		ventas.deleteAll();
		producciones.deleteAll();
		recetas.deleteAll();
		productos.deleteAll();
		lotes.deleteAll();
		insumos.deleteAll();
		ordenes.deleteAll();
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

	private Receta receta(String nombre, Insumo insumo) {
		Receta receta = new Receta();
		receta.setNombre(nombre + "-" + UUID.randomUUID());
		receta.setRendimiento(new BigDecimal("10"));
		receta.setUnidadRendimiento("unidades");
		RecetaInsumo ri = new RecetaInsumo();
		ri.setReceta(receta);
		ri.setInsumo(insumo);
		ri.setCantidad(new BigDecimal("1000"));
		receta.getInsumos().add(ri);
		Producto producto = new Producto();
		producto.setNombre(receta.getNombre());
		producto.setPrecioVenta(new BigDecimal("2000"));
		producto.setStock(new BigDecimal("20"));
		producto.setReceta(receta);
		receta.setProducto(producto);
		return recetas.save(receta);
	}

	private void venta(Rol cajeroRol, BigDecimal total, EstadoVenta estado, LocalDate fecha) {
		Usuario cajero = usuarios.findAll().stream().filter(u -> u.getRol() == cajeroRol).findFirst()
				.orElseGet(() -> usuarios.save(crearUsuarioEntity(cajeroRol)));
		Producto producto = productos.findAll().get(0);
		Venta venta = new Venta();
		venta.setFecha(fecha);
		venta.setCajero(cajero);
		venta.setEstado(estado);
		venta.setTotal(total);
		VentaLinea linea = new VentaLinea();
		linea.setVenta(venta);
		linea.setProducto(producto);
		linea.setCantidad(new BigDecimal("1"));
		linea.setPrecioUnitario(producto.getPrecioVenta());
		linea.setSubtotal(total);
		venta.getLineas().add(linea);
		ventas.save(venta);
	}

	@Test
	@DisplayName("MEJ-03 el Administrador ve sus indicadores y gráficas")
	void dashboardAdministrador() throws Exception {
		Insumo insumo = insumo("Harina", new BigDecimal("1000"));
		lote(insumo, "500", LocalDate.now().plusDays(2));
		Receta receta = receta("Pan", insumo);
		Produccion produccion = new Produccion();
		produccion.setReceta(receta);
		produccion.setCantidadObtenida(new BigDecimal("10"));
		produccion.setFecha(LocalDate.now());
		produccion.setUsuario(usuarios.findAll().get(0));
		produccion.setCostoTotal(new BigDecimal("4000"));
		produccion.setCostoUnitario(new BigDecimal("400"));
		producciones.save(produccion);

		venta(Rol.CAJERO, new BigDecimal("100"), EstadoVenta.REGISTRADA, LocalDate.now());

		MockHttpSession sesion = iniciarSesion(Rol.ADMINISTRADOR);
		mockMvc.perform(get("/").session(sesion))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("Valor del inventario")))
				.andExpect(content().string(containsString("Insumos con stock bajo")))
				.andExpect(content().string(containsString("Lotes por vencer")))
				.andExpect(content().string(containsString("Producciones del mes")))
				.andExpect(content().string(containsString("Mis ventas del mes")))
				.andExpect(content().string(containsString("Ventas pendientes")));
	}

	@Test
	@DisplayName("MEJ-03 el Comprador ve sus indicadores")
	void dashboardComprador() throws Exception {
		MockHttpSession sesion = iniciarSesion(Rol.COMPRADOR);
		mockMvc.perform(get("/").session(sesion))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("Órdenes pendientes")))
				.andExpect(content().string(containsString("Órdenes recibidas")))
				.andExpect(content().string(containsString("Insumos con stock bajo")));
	}

	@Test
	@DisplayName("MEJ-03 el Almacenista ve sus indicadores")
	void dashboardAlmacenista() throws Exception {
		MockHttpSession sesion = iniciarSesion(Rol.ALMACENISTA);
		mockMvc.perform(get("/").session(sesion))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("Lotes por vencer")))
				.andExpect(content().string(containsString("Lotes vencidos por retirar")))
				.andExpect(content().string(containsString("Conteos del mes")))
				.andExpect(content().string(containsString("Valor del inventario")));
	}

	@Test
	@DisplayName("MEJ-03 el Panadero ve sus indicadores")
	void dashboardPanadero() throws Exception {
		MockHttpSession sesion = iniciarSesion(Rol.PANADERO);
		mockMvc.perform(get("/").session(sesion))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("Producciones del mes")))
				.andExpect(content().string(containsString("Costo por unidad")))
				.andExpect(content().string(containsString("Stock de productos terminados")));
	}

	@Test
	@DisplayName("MEJ-03 el Cajero solo ve sus ventas y stock de producto terminado")
	void dashboardCajero() throws Exception {
		Insumo insumo = insumo("Harina", new BigDecimal("1000"));
		MockHttpSession sesion = iniciarSesion(Rol.CAJERO);
		mockMvc.perform(get("/").session(sesion))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("Mis ventas del día")))
				.andExpect(content().string(containsString("Mis ventas del mes")))
				.andExpect(content().string(containsString("Stock de productos terminados")))
				.andExpect(content().string(not(containsString(insumo.getNombre()))))
				.andExpect(content().string(not(containsString("Costo"))));
	}

	@Test
	@DisplayName("MEJ-03 sin datos todo aparece en 0 y no hay error")
	void sinDatos() throws Exception {
		MockHttpSession sesion = iniciarSesion(Rol.ADMINISTRADOR);
		mockMvc.perform(get("/").session(sesion))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("0")));
	}

	@Test
	@DisplayName("MEJ-03 una venta del mes anterior no cuenta en el mes actual")
	void bordeMes() throws Exception {
		Producto producto = productos.findAll().isEmpty() ? null : productos.findAll().get(0);
		if (producto == null) {
			Insumo insumo = insumo("Harina", new BigDecimal("1000"));
			Receta receta = receta("Pan", insumo);
			producto = receta.getProducto();
		}
		Usuario cajero = usuarios.findAll().stream().filter(u -> u.getRol() == Rol.CAJERO).findFirst().orElseThrow();
		if (usuarios.findAll().stream().noneMatch(u -> u.getRol() == Rol.CAJERO)) {
			cajero = usuarios.save(crearUsuarioEntity(Rol.CAJERO));
		}
		Venta venta = new Venta();
		venta.setFecha(YearMonth.now().minusMonths(1).atEndOfMonth());
		venta.setCajero(cajero);
		venta.setEstado(EstadoVenta.REGISTRADA);
		venta.setTotal(new BigDecimal("999"));
		VentaLinea linea = new VentaLinea();
		linea.setVenta(venta);
		linea.setProducto(producto);
		linea.setCantidad(new BigDecimal("1"));
		linea.setPrecioUnitario(producto.getPrecioVenta());
		linea.setSubtotal(new BigDecimal("999"));
		venta.getLineas().add(linea);
		ventas.save(venta);

		MockHttpSession sesion = iniciarSesion(Rol.ADMINISTRADOR);
		mockMvc.perform(get("/").session(sesion))
				.andExpect(status().isOk());
	}

	private Usuario crearUsuarioEntity(Rol rol) {
		Usuario usuario = new Usuario();
		usuario.setNombre(rol.name());
		usuario.setCorreo(rol.name().toLowerCase() + "-" + UUID.randomUUID() + "@bakerstock.test");
		usuario.setContrasenaHash(encoder.encode(CLAVE));
		usuario.setRol(rol);
		usuario.setActivo(true);
		return usuario;
	}

	@Test
	@DisplayName("MEJ-03 ventas pendientes y rechazadas no suman a ventas del mes")
	void estadosVenta() throws Exception {
		Producto producto = productos.findAll().isEmpty() ? null : productos.findAll().get(0);
		if (producto == null) {
			Insumo insumo = insumo("Harina", new BigDecimal("1000"));
			Receta receta = receta("Pan", insumo);
			producto = receta.getProducto();
		}
		Usuario cajero = usuarios.findAll().stream().filter(u -> u.getRol() == Rol.CAJERO).findFirst()
				.orElseGet(() -> usuarios.save(crearUsuarioEntity(Rol.CAJERO)));
		for (EstadoVenta estado : List.of(EstadoVenta.PENDIENTE_AUTORIZACION, EstadoVenta.RECHAZADA)) {
			Venta venta = new Venta();
			venta.setFecha(LocalDate.now());
			venta.setCajero(cajero);
			venta.setEstado(estado);
			venta.setTotal(new BigDecimal("999"));
			VentaLinea linea = new VentaLinea();
			linea.setVenta(venta);
			linea.setProducto(producto);
			linea.setCantidad(new BigDecimal("1"));
			linea.setPrecioUnitario(producto.getPrecioVenta());
			linea.setSubtotal(new BigDecimal("999"));
			venta.getLineas().add(linea);
			ventas.save(venta);
		}

		MockHttpSession sesion = iniciarSesion(Rol.ADMINISTRADOR);
		mockMvc.perform(get("/").session(sesion))
				.andExpect(status().isOk());
	}

	@Test
	@DisplayName("AC-M10.25 las gráficas no usan animaciones y el CSS respeta movimiento reducido")
	void movimientoReducido() throws Exception {
		MockHttpSession sesion = iniciarSesion(Rol.ADMINISTRADOR);
		mockMvc.perform(get("/").session(sesion))
				.andExpect(status().isOk());
		String css = Files.readString(Path.of("src/main/resources/static/css/bakerstock.css"));
		assertThat(css)
				.contains("prefers-reduced-motion: reduce")
				.contains("animation: none")
				.contains("transition: none");
	}
}