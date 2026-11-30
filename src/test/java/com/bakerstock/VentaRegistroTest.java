package com.bakerstock;

import java.math.BigDecimal;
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

import com.bakerstock.dominio.AccionAuditoria;
import com.bakerstock.dominio.EstadoVenta;
import com.bakerstock.dominio.EventoAuditoria;
import com.bakerstock.dominio.Insumo;
import com.bakerstock.dominio.Producto;
import com.bakerstock.dominio.Receta;
import com.bakerstock.dominio.RecetaInsumo;
import com.bakerstock.dominio.ResultadoAuditoria;
import com.bakerstock.dominio.Rol;
import com.bakerstock.dominio.UnidadBase;
import com.bakerstock.dominio.Usuario;
import com.bakerstock.dominio.Categoria;
import com.bakerstock.dominio.Venta;
import com.bakerstock.dominio.VentaLinea;
import com.bakerstock.repositorio.ProductoRepository;
import com.bakerstock.repositorio.RecetaRepository;
import com.bakerstock.repositorio.UsuarioRepository;
import com.bakerstock.repositorio.VentaRepository;
import com.bakerstock.repositorio.EventoAuditoriaRepository;
import com.bakerstock.repositorio.InsumoRepository;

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
class VentaRegistroTest {

	private static final String CLAVE = "ClaveSegura1*";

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
	private VentaRepository ventas;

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
				.andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl("/"))
				.andReturn();
		return (MockHttpSession) login.getRequest().getSession(false);
	}

	private MockHttpSession iniciarSesion(Rol rol) throws Exception {
		return iniciarSesion(crearUsuario(rol));
	}

	private Producto producto(String nombre, BigDecimal precio, BigDecimal stock) {
		Insumo insumo = new Insumo();
		insumo.setNombre("Harina-" + UUID.randomUUID());
		insumo.setUnidadBase(UnidadBase.G);
		insumo.setCategoria(Categoria.HARINAS);
		insumo.setStockMinimo(new BigDecimal("1000"));
		insumo.setActivo(true);
		insumo = insumos.save(insumo);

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
		producto.setNombre(nombre);
		producto.setPrecioVenta(precio);
		producto.setStock(stock);
		producto.setReceta(receta);
		receta.setProducto(producto);
		recetas.save(receta);
		return productos.findByReceta(receta).orElseThrow();
	}

	@Test
	@DisplayName("AC-010.1 el Cajero registra una venta de 5 con 20 en stock: quedan 15")
	void ventaDirecta() throws Exception {
		String correoCajero = crearUsuario(Rol.CAJERO);
		MockHttpSession sesion = iniciarSesion(correoCajero);
		Producto producto = producto("Pan", new BigDecimal("2000"), new BigDecimal("20"));

		mockMvc.perform(get("/ventas/nueva").session(sesion))
				.andExpect(status().isOk());

		mockMvc.perform(post("/ventas/nueva").session(sesion).with(csrf())
						.param("lineas[0].productoId", producto.getId().toString())
						.param("lineas[0].cantidad", "5"))
				.andExpect(status().is3xxRedirection())
				.andExpect(redirectedUrlPattern("/ventas/*"));

		Producto actualizado = productos.findById(producto.getId()).orElseThrow();
		assertThat(actualizado.getStock()).isEqualByComparingTo("15");

		Venta venta = ventas.findWithLineasById(ventas.findAllByOrderByFechaDescIdDesc().get(0).getId()).orElseThrow();
		assertThat(venta.getEstado()).isEqualTo(EstadoVenta.REGISTRADA);
		assertThat(venta.getLineas()).hasSize(1);
		assertThat(venta.getLineas().get(0).getPrecioUnitario()).isEqualByComparingTo("2000");
		assertThat(venta.getLineas().get(0).getSubtotal()).isEqualByComparingTo("10000");
		assertThat(venta.getTotal()).isEqualByComparingTo("10000");

		EventoAuditoria evento = auditoria.findByUsuarioCorreoAndAccion(correoCajero,
				AccionAuditoria.VENTA_REGISTRADA).stream().findFirst().orElseThrow();
		assertThat(evento.getResultado()).isEqualTo(ResultadoAuditoria.OK);
	}

	@Test
	@DisplayName("AC-010.2 con 3 panes, vender 4 se rechaza con STOCK_INSUFICIENTE y el stock sigue en 3")
	void stockInsuficiente() throws Exception {
		MockHttpSession sesion = iniciarSesion(Rol.CAJERO);
		Producto producto = producto("Pan", new BigDecimal("2000"), new BigDecimal("3"));

		mockMvc.perform(post("/ventas/nueva").session(sesion).with(csrf())
						.param("lineas[0].productoId", producto.getId().toString())
						.param("lineas[0].cantidad", "4"))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("No hay suficiente")))
				.andExpect(content().string(containsString(producto.getNombre())));

		Producto actualizado = productos.findById(producto.getId()).orElseThrow();
		assertThat(actualizado.getStock()).isEqualByComparingTo("3");
	}

	@Test
	@DisplayName("AC-010.7 vender exactamente el stock disponible se acepta y deja el stock en 0")
	void stockExacto() throws Exception {
		MockHttpSession sesion = iniciarSesion(Rol.CAJERO);
		Producto producto = producto("Pan", new BigDecimal("2000"), new BigDecimal("5"));

		mockMvc.perform(post("/ventas/nueva").session(sesion).with(csrf())
						.param("lineas[0].productoId", producto.getId().toString())
						.param("lineas[0].cantidad", "5"))
				.andExpect(status().is3xxRedirection());

		Producto actualizado = productos.findById(producto.getId()).orElseThrow();
		assertThat(actualizado.getStock()).isEqualByComparingTo("0");
	}

	@Test
	@DisplayName("AC-010.8 una cantidad 0 o negativa se rechaza con DATO_INVALIDO")
	void cantidadInvalida() throws Exception {
		MockHttpSession sesion = iniciarSesion(Rol.CAJERO);
		Producto producto = producto("Pan", new BigDecimal("2000"), new BigDecimal("5"));

		mockMvc.perform(post("/ventas/nueva").session(sesion).with(csrf())
						.param("lineas[0].productoId", producto.getId().toString())
						.param("lineas[0].cantidad", "0"))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("La cantidad debe ser mayor que 0")));
	}

	@Test
	@DisplayName("HU-15 no se permite el mismo producto repetido ni una venta sin líneas")
	void validacionesVenta() throws Exception {
		MockHttpSession sesion = iniciarSesion(Rol.CAJERO);
		Producto producto = producto("Pan", new BigDecimal("2000"), new BigDecimal("5"));
		long antes = ventas.count();

		mockMvc.perform(post("/ventas/nueva").session(sesion).with(csrf())
						.param("lineas[0].productoId", producto.getId().toString())
						.param("lineas[0].cantidad", "2")
						.param("lineas[1].productoId", producto.getId().toString())
						.param("lineas[1].cantidad", "1"))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("está repetido en la venta")));

		mockMvc.perform(post("/ventas/nueva").session(sesion).with(csrf()))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("Selecciona un producto para esta línea de la venta")));

		assertThat(ventas.count()).isEqualTo(antes);
	}

	@Test
	@DisplayName("REQ-BAK-M13 el formulario ofrece todo producto con stock; los sin precio aparecen deshabilitados")
	void productosVendibles() throws Exception {
		MockHttpSession sesion = iniciarSesion(Rol.CAJERO);
		Producto conPrecio = producto("Pan vendible", new BigDecimal("2000"), new BigDecimal("5"));
		Producto sinPrecio = producto("Pan sin precio", new BigDecimal("0"), new BigDecimal("5"));
		Producto sinStock = producto("Pan sin stock", new BigDecimal("2000"), new BigDecimal("0"));

		String cuerpo = mockMvc.perform(get("/ventas/nueva").session(sesion))
				.andExpect(status().isOk())
				.andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);

		assertThat(cuerpo).contains(conPrecio.getNombre());
		assertThat(cuerpo).contains(sinPrecio.getNombre());
		assertThat(cuerpo).contains("Sin precio: el Administrador debe fijarlo");
		assertThat(cuerpo).doesNotContain(sinStock.getNombre());
	}

	@Test
	@DisplayName("REQ-BAK-M13 un producto sin precio se rechaza si se fuerza la petición")
	void productoSinPrecioRechazado() throws Exception {
		MockHttpSession sesion = iniciarSesion(Rol.CAJERO);
		Producto sinPrecio = producto("Pan forzado", new BigDecimal("0"), new BigDecimal("5"));
		long antes = ventas.count();

		mockMvc.perform(post("/ventas/nueva").session(sesion).with(csrf())
						.param("lineas[0].productoId", sinPrecio.getId().toString())
						.param("lineas[0].cantidad", "1"))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("no tiene precio de venta")));

		assertThat(ventas.count()).isEqualTo(antes);
	}

	@Test
	@DisplayName("HU-15 el Administrador consulta ventas, pero no registra")
	void administradorConsultaPeroNoRegistra() throws Exception {
		MockHttpSession sesionCajero = iniciarSesion(Rol.CAJERO);
		Producto producto = producto("Pan", new BigDecimal("2000"), new BigDecimal("20"));
		mockMvc.perform(post("/ventas/nueva").session(sesionCajero).with(csrf())
						.param("lineas[0].productoId", producto.getId().toString())
						.param("lineas[0].cantidad", "5"))
				.andExpect(status().is3xxRedirection());

		MockHttpSession sesionAdmin = iniciarSesion(Rol.ADMINISTRADOR);
		mockMvc.perform(get("/ventas").session(sesionAdmin))
				.andExpect(status().isOk());
		Long id = ventas.findAll().get(ventas.findAll().size() - 1).getId();
		mockMvc.perform(get("/ventas/" + id).session(sesionAdmin))
				.andExpect(status().isOk());

		mockMvc.perform(get("/ventas/nueva").session(sesionAdmin))
				.andExpect(status().isForbidden());
		mockMvc.perform(post("/ventas/nueva").session(sesionAdmin).with(csrf())
						.param("lineas[0].productoId", producto.getId().toString())
						.param("lineas[0].cantidad", "1"))
				.andExpect(status().isForbidden());
	}

	@Test
	@DisplayName("HU-15 los demás roles reciben 403 en /ventas")
	void rolesNoAutorizados() throws Exception {
		for (Rol rol : List.of(Rol.PANADERO, Rol.ALMACENISTA, Rol.COMPRADOR)) {
			MockHttpSession sesion = iniciarSesion(rol);
			mockMvc.perform(get("/ventas").session(sesion))
					.andExpect(status().isForbidden());
			mockMvc.perform(get("/ventas/nueva").session(sesion))
					.andExpect(status().isForbidden());
		}
	}
}