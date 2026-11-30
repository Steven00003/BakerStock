package com.bakerstock;

import java.math.BigDecimal;
import java.time.LocalDate;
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

import com.bakerstock.dominio.Categoria;
import com.bakerstock.dominio.Insumo;
import com.bakerstock.dominio.Lote;
import com.bakerstock.dominio.Producto;
import com.bakerstock.dominio.Receta;
import com.bakerstock.dominio.RecetaInsumo;
import com.bakerstock.dominio.Rol;
import com.bakerstock.dominio.UnidadBase;
import com.bakerstock.dominio.Usuario;
import com.bakerstock.repositorio.InsumoRepository;
import com.bakerstock.repositorio.LoteRepository;
import com.bakerstock.repositorio.ProductoRepository;
import com.bakerstock.repositorio.RecetaRepository;
import com.bakerstock.repositorio.UsuarioRepository;
import com.bakerstock.repositorio.VentaRepository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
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
class ProductoSinPrecioTest {

	private static final String CLAVE = "ClaveSegura1*";
	private static final String RAZON = "Sin precio: el Administrador debe fijarlo";
	private static final String AVISO = "Este producto aún no tiene precio; no se podrá vender hasta que el Administrador lo fije.";

	@Autowired
	private MockMvc mockMvc;
	@Autowired
	private UsuarioRepository usuarios;
	@Autowired
	private InsumoRepository insumos;
	@Autowired
	private RecetaRepository recetas;
	@Autowired
	private ProductoRepository productos;
	@Autowired
	private LoteRepository lotes;
	@Autowired
	private RecetaRepository recetasRepo;
	@Autowired
	private VentaRepository ventas;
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

	private MockHttpSession iniciarSesion(Rol rol) throws Exception {
		String correo = crearUsuario(rol);
		MvcResult login = mockMvc.perform(formLogin().user(correo).password(CLAVE))
				.andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl("/"))
				.andReturn();
		return (MockHttpSession) login.getRequest().getSession(false);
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

	private Producto producto(String nombre, String precio, String stock) {
		Insumo insumo = insumo("Harina");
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
		producto.setPrecioVenta(new BigDecimal(precio));
		producto.setStock(new BigDecimal(stock));
		producto.setReceta(receta);
		receta.setProducto(producto);
		recetas.save(receta);
		return productos.findByReceta(receta).orElseThrow();
	}

	private void fijarPrecio(Long productoId, String precio) throws Exception {
		mockMvc.perform(post("/productos/" + productoId + "/precio").session(iniciarSesion(Rol.ADMINISTRADOR)).with(csrf())
						.param("precioVenta", precio))
				.andExpect(status().is3xxRedirection());
	}

	@Test
	@DisplayName("REQ-BAK-M13 producto con stock y precio 0 aparece deshabilitado con su razón")
	void productoDeshabilitado() throws Exception {
		Producto sinPrecio = producto("Pan sin precio", "0", "5");
		mockMvc.perform(get("/ventas/nueva").session(iniciarSesion(Rol.CAJERO)))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString(sinPrecio.getNombre())))
				.andExpect(content().string(containsString(RAZON)))
				.andExpect(content().string(containsString("disabled")));
	}

	@Test
	@DisplayName("REQ-BAK-M13 una venta forzada del producto sin precio se rechaza con mensaje específico")
	void ventaForzadaRechazada() throws Exception {
		Producto sinPrecio = producto("Pan forzado", "0", "5");
		mockMvc.perform(post("/ventas/nueva").session(iniciarSesion(Rol.CAJERO)).with(csrf())
						.param("lineas[0].productoId", sinPrecio.getId().toString())
						.param("lineas[0].cantidad", "1"))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString(sinPrecio.getNombre())))
				.andExpect(content().string(containsString("no tiene precio de venta")))
				.andExpect(content().string(containsString("Administrador lo fije")));
		assertThat(productos.findById(sinPrecio.getId()).orElseThrow().getStock()).isEqualByComparingTo("5");
	}

	@Test
	@DisplayName("REQ-BAK-M13 el producto se vende en cuanto tiene precio, sin reiniciar ni recargar datos")
	void ventaTrasFijarPrecio() throws Exception {
		Producto producto = producto("Pan con precio nuevo", "0", "5");
		MockHttpSession cajero = iniciarSesion(Rol.CAJERO);
		fijarPrecio(producto.getId(), "2000");

		MvcResult formulario = mockMvc.perform(get("/ventas/nueva").session(cajero))
				.andExpect(status().isOk())
				.andReturn();
		String html = formulario.getResponse().getContentAsString();
		assertThat(html).contains(producto.getNombre());
		int posicion = html.indexOf(">" + producto.getNombre() + "</option>");
		assertThat(posicion).isPositive();
		String opcion = html.substring(html.lastIndexOf("<option", posicion), posicion);
		assertThat(opcion).contains("data-precio=\"2000\"").doesNotContain("disabled", RAZON);

		mockMvc.perform(post("/ventas/nueva").session(cajero).with(csrf())
						.param("lineas[0].productoId", producto.getId().toString())
						.param("lineas[0].cantidad", "2"))
				.andExpect(status().is3xxRedirection())
				.andExpect(redirectedUrlPattern("/ventas/*"));
		assertThat(productos.findById(producto.getId()).orElseThrow().getStock()).isEqualByComparingTo("3");
		assertThat(ventas.count()).isPositive();
	}

	@Test
	@DisplayName("REQ-BAK-M13 la producción de un producto sin precio muestra el aviso con su texto")
	void avisoEnProduccion() throws Exception {
		Producto producto = producto("Pan producido sin precio", "0", "0");
		Insumo insumo = recetasRepo.findWithInsumosById(producto.getReceta().getId()).orElseThrow()
				.getInsumos().get(0).getInsumo();
		Lote lote = new Lote();
		lote.setInsumo(insumo);
		lote.setNumeroLote("LOTE-" + UUID.randomUUID());
		lote.setCantidadInicial(new BigDecimal("1000"));
		lote.setCantidadActual(new BigDecimal("1000"));
		lote.setCostoUnitario(new BigDecimal("2.00"));
		lote.setFechaRecepcion(LocalDate.now());
		lote.setFechaVencimiento(LocalDate.now().plusDays(30));
		lotes.save(lote);

		MvcResult produccion = mockMvc.perform(post("/produccion/nueva").session(iniciarSesion(Rol.PANADERO)).with(csrf())
						.param("recetaId", producto.getReceta().getId().toString())
						.param("cantidadObtenida", "10"))
				.andExpect(status().is3xxRedirection())
				.andExpect(redirectedUrlPattern("/produccion/*?sinPrecio=*"))
				.andReturn();
		String url = produccion.getResponse().getRedirectedUrl();

		mockMvc.perform(get(url).session(iniciarSesion(Rol.PANADERO)))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString(AVISO)))
				.andExpect(content().string(not(containsString("Fijar precio"))));
	}

	@Test
	@DisplayName("REQ-BAK-M13 la alerta aparece en /alertas y en el dashboard del Administrador con enlace de edición")
	void alertaAdministrador() throws Exception {
		Producto sinPrecio = producto("Pan alerta administrador", "0", "10");
		MockHttpSession admin = iniciarSesion(Rol.ADMINISTRADOR);
		String enlace = "/productos/" + sinPrecio.getId() + "/precio";

		mockMvc.perform(get("/alertas").session(admin))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("Productos con stock y sin precio")))
				.andExpect(content().string(containsString(sinPrecio.getNombre())))
				.andExpect(content().string(containsString(enlace)))
				.andExpect(content().string(containsString("Fijar precio")));

		MvcResult inicio = mockMvc.perform(get("/").session(admin))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("Productos con stock y sin precio")))
				.andExpect(content().string(containsString(enlace)))
				.andReturn();
		assertThat(((Number) inicio.getModelAndView().getModel().get("productosSinPrecio")).longValue()).isPositive();
	}

	@Test
	@DisplayName("REQ-BAK-M13 el Cajero ve el aviso sin enlace de edición y nunca insumos ni lotes")
	void avisoCajeroSinEdicion() throws Exception {
		Producto sinPrecio = producto("Pan alerta cajero", "0", "10");
		mockMvc.perform(get("/alertas").session(iniciarSesion(Rol.CAJERO)))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("Productos con stock y sin precio")))
				.andExpect(content().string(containsString(sinPrecio.getNombre())))
				.andExpect(content().string(containsString(RAZON)))
				.andExpect(content().string(not(containsString("Fijar precio"))))
				.andExpect(content().string(not(containsString("Insumos con stock bajo"))))
				.andExpect(content().string(not(containsString("Lotes por vencer"))));
	}

	@Test
	@DisplayName("REQ-BAK-M13 al fijar precio el producto deja de aparecer en la alerta")
	void alertaDesapareceConPrecio() throws Exception {
		Producto producto = producto("Pan ya precio", "0", "10");
		fijarPrecio(producto.getId(), "2500");
		mockMvc.perform(get("/alertas").session(iniciarSesion(Rol.ADMINISTRADOR)))
				.andExpect(status().isOk())
				.andExpect(content().string(not(containsString(producto.getNombre()))))
				.andExpect(content().string(not(containsString("/productos/" + producto.getId() + "/precio"))));
	}
}
