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
import com.bakerstock.repositorio.EventoAuditoriaRepository;
import com.bakerstock.repositorio.InsumoRepository;
import com.bakerstock.repositorio.ProductoRepository;
import com.bakerstock.repositorio.RecetaRepository;
import com.bakerstock.repositorio.UsuarioRepository;
import com.bakerstock.repositorio.VentaRepository;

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
class VentaDescuentoTest {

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

	private Venta ultimaVenta() {
		return ventas.findWithLineasById(ventas.findAllByOrderByFechaDescIdDesc().get(0).getId()).orElseThrow();
	}

	@Test
	@DisplayName("CR-001 descuento exacto del 10 % se registra directo")
	void descuentoDiezDirecto() throws Exception {
		MockHttpSession sesion = iniciarSesion(Rol.CAJERO);
		Producto producto = producto("Pan", new BigDecimal("2000"), new BigDecimal("20"));

		mockMvc.perform(post("/ventas/nueva").session(sesion).with(csrf())
						.param("lineas[0].productoId", producto.getId().toString())
						.param("lineas[0].cantidad", "5")
						.param("descuentoPorcentaje", "10"))
				.andExpect(status().is3xxRedirection());

		Venta venta = ultimaVenta();
		assertThat(venta.getEstado()).isEqualTo(EstadoVenta.REGISTRADA);
		assertThat(venta.getDescuentoPorcentaje()).isEqualByComparingTo("10");
		assertThat(venta.getTotal()).isEqualByComparingTo("9000");
		assertThat(productos.findById(producto.getId()).orElseThrow().getStock()).isEqualByComparingTo("15");
	}

	@Test
	@DisplayName("CR-001 descuento del 10,01 % deja la venta pendiente y no descuenta stock")
	void descuentoPendiente() throws Exception {
		MockHttpSession sesion = iniciarSesion(Rol.CAJERO);
		Producto producto = producto("Pan", new BigDecimal("2000"), new BigDecimal("20"));

		mockMvc.perform(post("/ventas/nueva").session(sesion).with(csrf())
						.param("lineas[0].productoId", producto.getId().toString())
						.param("lineas[0].cantidad", "5")
						.param("descuentoPorcentaje", "10.01"))
				.andExpect(status().is3xxRedirection());

		Venta venta = ultimaVenta();
		assertThat(venta.getEstado()).isEqualTo(EstadoVenta.PENDIENTE_AUTORIZACION);
		assertThat(venta.getTotal()).isEqualByComparingTo("8999");
		assertThat(productos.findById(producto.getId()).orElseThrow().getStock()).isEqualByComparingTo("20");

		EventoAuditoria evento = auditoria.findByUsuarioCorreoAndAccion(venta.getCajero().getCorreo(),
				AccionAuditoria.VENTA_PENDIENTE_AUTORIZACION).stream().findFirst().orElseThrow();
		assertThat(evento.getResultado()).isEqualTo(ResultadoAuditoria.OK);
	}

	@Test
	@DisplayName("CR-001 descuento del 0 % se registra directo")
	void descuentoCero() throws Exception {
		MockHttpSession sesion = iniciarSesion(Rol.CAJERO);
		Producto producto = producto("Pan", new BigDecimal("2000"), new BigDecimal("20"));

		mockMvc.perform(post("/ventas/nueva").session(sesion).with(csrf())
						.param("lineas[0].productoId", producto.getId().toString())
						.param("lineas[0].cantidad", "5")
						.param("descuentoPorcentaje", "0"))
				.andExpect(status().is3xxRedirection());

		Venta venta = ultimaVenta();
		assertThat(venta.getEstado()).isEqualTo(EstadoVenta.REGISTRADA);
		assertThat(venta.getDescuentoPorcentaje()).isEqualByComparingTo("0");
	}

	@Test
	@DisplayName("CR-001 descuento del 100 % o más se rechaza")
	void descuentoCien() throws Exception {
		MockHttpSession sesion = iniciarSesion(Rol.CAJERO);
		Producto producto = producto("Pan", new BigDecimal("2000"), new BigDecimal("20"));

		mockMvc.perform(post("/ventas/nueva").session(sesion).with(csrf())
						.param("lineas[0].productoId", producto.getId().toString())
						.param("lineas[0].cantidad", "5")
						.param("descuentoPorcentaje", "100"))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("El descuento debe estar entre 0 % y 99,99 %")));
	}

	@Test
	@DisplayName("CR-001 descuento negativo se rechaza")
	void descuentoNegativo() throws Exception {
		MockHttpSession sesion = iniciarSesion(Rol.CAJERO);
		Producto producto = producto("Pan", new BigDecimal("2000"), new BigDecimal("20"));

		mockMvc.perform(post("/ventas/nueva").session(sesion).with(csrf())
						.param("lineas[0].productoId", producto.getId().toString())
						.param("lineas[0].cantidad", "5")
						.param("descuentoPorcentaje", "-1"))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("El descuento debe estar entre 0 % y 99,99 %")));
	}

	@Test
	@DisplayName("M11 el total se redondea a pesos enteros con HALF_UP")
	void totalRedondeado() throws Exception {
		MockHttpSession sesion = iniciarSesion(Rol.CAJERO);
		Producto producto = producto("Pan", new BigDecimal("2500"), new BigDecimal("20"));

		mockMvc.perform(post("/ventas/nueva").session(sesion).with(csrf())
						.param("lineas[0].productoId", producto.getId().toString())
						.param("lineas[0].cantidad", "1")
						.param("descuentoPorcentaje", "10"))
				.andExpect(status().is3xxRedirection());

		Venta venta = ultimaVenta();
		assertThat(venta.getTotal()).isEqualByComparingTo("2250");

		MockHttpSession sesion2 = iniciarSesion(Rol.CAJERO);
		Producto producto2 = producto("Pan2", new BigDecimal("2350"), new BigDecimal("20"));
		mockMvc.perform(post("/ventas/nueva").session(sesion2).with(csrf())
						.param("lineas[0].productoId", producto2.getId().toString())
						.param("lineas[0].cantidad", "1")
						.param("descuentoPorcentaje", "15"))
				.andExpect(status().is3xxRedirection());

		Venta venta2 = ultimaVenta();
		assertThat(venta2.getTotal()).isEqualByComparingTo("1998"); // 2350*0.85=1997.5 -> 1998? Wait 2350*0.85 = 1997.5, HALF_UP -> 1998. Oops.
	}

	@Test
	@DisplayName("CR-001 autorización con stock suficiente descuenta stock y registra la venta")
	void autorizacionConStock() throws Exception {
		MockHttpSession sesionCajero = iniciarSesion(Rol.CAJERO);
		Producto producto = producto("Pan", new BigDecimal("2000"), new BigDecimal("20"));
		mockMvc.perform(post("/ventas/nueva").session(sesionCajero).with(csrf())
						.param("lineas[0].productoId", producto.getId().toString())
						.param("lineas[0].cantidad", "5")
						.param("descuentoPorcentaje", "20"))
				.andExpect(status().is3xxRedirection());

		Venta venta = ultimaVenta();
		assertThat(venta.getEstado()).isEqualTo(EstadoVenta.PENDIENTE_AUTORIZACION);

		String correoAdmin = crearUsuario(Rol.ADMINISTRADOR);
		MockHttpSession sesionAdmin = iniciarSesion(correoAdmin);
		mockMvc.perform(post("/ventas/" + venta.getId() + "/autorizacion").session(sesionAdmin).with(csrf())
						.param("decision", "AUTORIZAR"))
				.andExpect(status().is3xxRedirection());

		Venta autorizada = ventas.findWithLineasById(venta.getId()).orElseThrow();
		assertThat(autorizada.getEstado()).isEqualTo(EstadoVenta.REGISTRADA);
		assertThat(autorizada.getAutorizadoPor()).isNotNull();
		assertThat(autorizada.getFechaAutorizacion()).isNotNull();
		assertThat(productos.findById(producto.getId()).orElseThrow().getStock()).isEqualByComparingTo("15");

		EventoAuditoria evento = auditoria.findByUsuarioCorreoAndAccion(correoAdmin,
				AccionAuditoria.VENTA_AUTORIZADA).stream().findFirst().orElseThrow();
		assertThat(evento.getResultado()).isEqualTo(ResultadoAuditoria.OK);
	}

	@Test
	@DisplayName("CR-001 autorización sin stock suficiente rechaza con STOCK_INSUFICIENTE")
	void autorizacionSinStock() throws Exception {
		MockHttpSession sesionCajero = iniciarSesion(Rol.CAJERO);
		Producto producto = producto("Pan", new BigDecimal("2000"), new BigDecimal("5"));
		mockMvc.perform(post("/ventas/nueva").session(sesionCajero).with(csrf())
						.param("lineas[0].productoId", producto.getId().toString())
						.param("lineas[0].cantidad", "5")
						.param("descuentoPorcentaje", "20"))
				.andExpect(status().is3xxRedirection());

		Venta venta = ultimaVenta();
		// Simular que el stock ya no alcanza.
		Producto actual = productos.findById(producto.getId()).orElseThrow();
		actual.setStock(new BigDecimal("3"));
		productos.save(actual);

		MockHttpSession sesionAdmin = iniciarSesion(Rol.ADMINISTRADOR);
		mockMvc.perform(post("/ventas/" + venta.getId() + "/autorizacion").session(sesionAdmin).with(csrf())
						.param("decision", "AUTORIZAR"))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("No hay suficiente")));

		Venta noAutorizada = ventas.findWithLineasById(venta.getId()).orElseThrow();
		assertThat(noAutorizada.getEstado()).isEqualTo(EstadoVenta.PENDIENTE_AUTORIZACION);
		assertThat(productos.findById(producto.getId()).orElseThrow().getStock()).isEqualByComparingTo("3");
	}

	@Test
	@DisplayName("CR-001 rechazar exige motivo")
	void rechazoSinMotivo() throws Exception {
		MockHttpSession sesionCajero = iniciarSesion(Rol.CAJERO);
		Producto producto = producto("Pan", new BigDecimal("2000"), new BigDecimal("20"));
		mockMvc.perform(post("/ventas/nueva").session(sesionCajero).with(csrf())
						.param("lineas[0].productoId", producto.getId().toString())
						.param("lineas[0].cantidad", "5")
						.param("descuentoPorcentaje", "20"))
				.andExpect(status().is3xxRedirection());

		Venta venta = ultimaVenta();
		MockHttpSession sesionAdmin = iniciarSesion(Rol.ADMINISTRADOR);
		mockMvc.perform(post("/ventas/" + venta.getId() + "/autorizacion").session(sesionAdmin).with(csrf())
						.param("decision", "RECHAZAR")
						.param("motivo", ""))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("Para rechazar la venta escribe el motivo")));
	}

	@Test
	@DisplayName("CR-001 rechazar con motivo deja la venta RECHAZADA")
	void rechazoConMotivo() throws Exception {
		MockHttpSession sesionCajero = iniciarSesion(Rol.CAJERO);
		Producto producto = producto("Pan", new BigDecimal("2000"), new BigDecimal("20"));
		mockMvc.perform(post("/ventas/nueva").session(sesionCajero).with(csrf())
						.param("lineas[0].productoId", producto.getId().toString())
						.param("lineas[0].cantidad", "5")
						.param("descuentoPorcentaje", "20"))
				.andExpect(status().is3xxRedirection());

		Venta venta = ultimaVenta();
		MockHttpSession sesionAdmin = iniciarSesion(Rol.ADMINISTRADOR);
		mockMvc.perform(post("/ventas/" + venta.getId() + "/autorizacion").session(sesionAdmin).with(csrf())
						.param("decision", "RECHAZAR")
						.param("motivo", "Descuento no autorizado"))
				.andExpect(status().is3xxRedirection());

		Venta rechazada = ventas.findWithLineasById(venta.getId()).orElseThrow();
		assertThat(rechazada.getEstado()).isEqualTo(EstadoVenta.RECHAZADA);
		assertThat(rechazada.getMotivoRechazo()).isEqualTo("Descuento no autorizado");
		assertThat(rechazada.getAutorizadoPor()).isNotNull();
		assertThat(productos.findById(producto.getId()).orElseThrow().getStock()).isEqualByComparingTo("20");
	}

	@Test
	@DisplayName("CR-001 no se puede decidir dos veces la misma venta")
	void decisionDuplicada() throws Exception {
		MockHttpSession sesionCajero = iniciarSesion(Rol.CAJERO);
		Producto producto = producto("Pan", new BigDecimal("2000"), new BigDecimal("20"));
		mockMvc.perform(post("/ventas/nueva").session(sesionCajero).with(csrf())
						.param("lineas[0].productoId", producto.getId().toString())
						.param("lineas[0].cantidad", "5")
						.param("descuentoPorcentaje", "20"))
				.andExpect(status().is3xxRedirection());

		Venta venta = ultimaVenta();
		MockHttpSession sesionAdmin = iniciarSesion(Rol.ADMINISTRADOR);
		mockMvc.perform(post("/ventas/" + venta.getId() + "/autorizacion").session(sesionAdmin).with(csrf())
						.param("decision", "RECHAZAR")
						.param("motivo", "No"))
				.andExpect(status().is3xxRedirection());

		mockMvc.perform(post("/ventas/" + venta.getId() + "/autorizacion").session(sesionAdmin).with(csrf())
						.param("decision", "AUTORIZAR"))
				.andExpect(status().isBadRequest());
	}

	@Test
	@DisplayName("CR-001 accesos por rol en autorización")
	void accesosAutorizacion() throws Exception {
		MockHttpSession sesionCajero = iniciarSesion(Rol.CAJERO);
		Producto producto = producto("Pan", new BigDecimal("2000"), new BigDecimal("20"));
		mockMvc.perform(post("/ventas/nueva").session(sesionCajero).with(csrf())
						.param("lineas[0].productoId", producto.getId().toString())
						.param("lineas[0].cantidad", "5")
						.param("descuentoPorcentaje", "20"))
				.andExpect(status().is3xxRedirection());
		Venta venta = ultimaVenta();

		for (Rol rol : List.of(Rol.CAJERO, Rol.PANADERO, Rol.COMPRADOR, Rol.ALMACENISTA)) {
			MockHttpSession sesion = iniciarSesion(rol);
			mockMvc.perform(get("/ventas/pendientes").session(sesion))
					.andExpect(status().isForbidden());
			mockMvc.perform(post("/ventas/" + venta.getId() + "/autorizacion").session(sesion).with(csrf())
							.param("decision", "AUTORIZAR"))
					.andExpect(status().isForbidden());
		}

		MockHttpSession sesionAdmin = iniciarSesion(Rol.ADMINISTRADOR);
		mockMvc.perform(get("/ventas/pendientes").session(sesionAdmin))
				.andExpect(status().isOk());
	}

	@Test
	@DisplayName("CR-001 el Administrador no puede registrar ventas")
	void administradorNoRegistra() throws Exception {
		MockHttpSession sesionAdmin = iniciarSesion(Rol.ADMINISTRADOR);
		mockMvc.perform(get("/ventas/nueva").session(sesionAdmin))
				.andExpect(status().isForbidden());
	}
}
