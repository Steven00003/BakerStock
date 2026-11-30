package com.bakerstock;

import java.math.BigDecimal;
import java.time.LocalDate;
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

import com.bakerstock.dominio.Categoria;
import com.bakerstock.dominio.EstadoVenta;
import com.bakerstock.dominio.Insumo;
import com.bakerstock.dominio.Producto;
import com.bakerstock.dominio.Receta;
import com.bakerstock.dominio.RecetaInsumo;
import com.bakerstock.dominio.Rol;
import com.bakerstock.dominio.UnidadBase;
import com.bakerstock.dominio.Usuario;
import com.bakerstock.dominio.Venta;
import com.bakerstock.dominio.VentaLinea;
import com.bakerstock.repositorio.InsumoRepository;
import com.bakerstock.repositorio.RecetaRepository;
import com.bakerstock.repositorio.UsuarioRepository;
import com.bakerstock.repositorio.VentaRepository;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class TicketVentaTest {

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
	private VentaRepository ventas;
	@Autowired
	private PasswordEncoder encoder;

	private Usuario crearUsuario(Rol rol) {
		Usuario usuario = new Usuario();
		usuario.setNombre(rol.name());
		usuario.setCorreo(rol.name().toLowerCase() + "-ticket-" + UUID.randomUUID() + "@bakerstock.test");
		usuario.setContrasenaHash(encoder.encode(CLAVE));
		usuario.setRol(rol);
		usuario.setActivo(true);
		return usuarios.save(usuario);
	}

	private MockHttpSession iniciarSesion(Usuario usuario) throws Exception {
		MvcResult login = mockMvc.perform(formLogin().user(usuario.getCorreo()).password(CLAVE))
				.andExpect(redirectedUrl("/"))
				.andReturn();
		return (MockHttpSession) login.getRequest().getSession(false);
	}

	private Producto crearProducto(String nombreProducto, String nombreInsumo) {
		Insumo insumo = new Insumo();
		insumo.setNombre(nombreInsumo);
		insumo.setUnidadBase(UnidadBase.G);
		insumo.setCategoria(Categoria.HARINAS);
		insumo.setStockMinimo(BigDecimal.ZERO);
		insumo.setActivo(true);
		insumo = insumos.save(insumo);

		Receta receta = new Receta();
		receta.setNombre(nombreProducto);
		receta.setRendimiento(BigDecimal.TEN);
		receta.setUnidadRendimiento("unidades");
		RecetaInsumo ri = new RecetaInsumo();
		ri.setReceta(receta);
		ri.setInsumo(insumo);
		ri.setCantidad(new BigDecimal("1000"));
		receta.getInsumos().add(ri);
		Producto producto = new Producto();
		producto.setNombre(nombreProducto);
		producto.setPrecioVenta(new BigDecimal("2000"));
		producto.setStock(new BigDecimal("20"));
		producto.setReceta(receta);
		receta.setProducto(producto);
		return recetas.save(receta).getProducto();
	}

	private Venta crearVenta(Usuario cajero, EstadoVenta estado, Producto producto,
			BigDecimal descuento, BigDecimal total) {
		Venta venta = new Venta();
		venta.setFecha(LocalDate.now());
		venta.setCajero(cajero);
		venta.setEstado(estado);
		venta.setDescuentoPorcentaje(descuento);
		venta.setTotal(total);
		VentaLinea linea = new VentaLinea();
		linea.setVenta(venta);
		linea.setProducto(producto);
		linea.setCantidad(new BigDecimal("5"));
		linea.setPrecioUnitario(new BigDecimal("2000"));
		linea.setSubtotal(new BigDecimal("10000"));
		venta.getLineas().add(linea);
		return ventas.save(venta);
	}

	@Test
	@DisplayName("AC-M10.27 y AC-M10.28 el Cajero obtiene el ticket de su venta registrada")
	void cajeroPropio() throws Exception {
		Usuario cajero = crearUsuario(Rol.CAJERO);
		String producto = "PanTicket-" + UUID.randomUUID();
		String insumo = "HarinaTicket-" + UUID.randomUUID();
		Venta venta = crearVenta(cajero, EstadoVenta.REGISTRADA, crearProducto(producto, insumo),
				new BigDecimal("10"), new BigDecimal("9000"));
		MockHttpSession sesion = iniciarSesion(cajero);

		mockMvc.perform(get("/ventas/{id}/ticket", venta.getId()).session(sesion))
				.andExpect(status().isOk())
				.andExpect(view().name("ventas/ticket"))
				.andExpect(content().string(containsString("BakerStock")))
				.andExpect(content().string(containsString("Venta N. " + venta.getId())))
				.andExpect(content().string(containsString(cajero.getCorreo())))
				.andExpect(content().string(containsString(producto)))
				.andExpect(content().string(containsString("$10.000")))
				.andExpect(content().string(containsString("10%")))
				.andExpect(content().string(containsString("-$1.000")))
				.andExpect(content().string(containsString("$9.000")))
				.andExpect(content().string(containsString("Gracias por su compra")))
				.andExpect(content().string(containsString("data-ticket-imprimir")))
				.andExpect(content().string(not(containsString(insumo))))
				.andExpect(content().string(not(containsString("Costo"))))
				.andExpect(content().string(not(containsString("barra-lateral"))));
	}

	@Test
	@DisplayName("AC-M10.30 el Cajero no ve el ticket de otro cajero")
	void cajeroAjeno() throws Exception {
		Usuario propietario = crearUsuario(Rol.CAJERO);
		Usuario otro = crearUsuario(Rol.CAJERO);
		String producto = "PanAjeno-" + UUID.randomUUID();
		Venta venta = crearVenta(propietario, EstadoVenta.REGISTRADA,
				crearProducto(producto, "HarinaAjena-" + UUID.randomUUID()),
				BigDecimal.ZERO, new BigDecimal("10000"));
		MockHttpSession sesion = iniciarSesion(otro);

		mockMvc.perform(get("/ventas/{id}/ticket", venta.getId()).session(sesion))
				.andExpect(status().isForbidden())
				.andExpect(content().string(not(containsString(producto))));
	}

	@Test
	@DisplayName("AC-M10.31 el Administrador consulta el ticket de cualquier venta")
	void administradorCualquiera() throws Exception {
		Usuario cajero = crearUsuario(Rol.CAJERO);
		Usuario administrador = crearUsuario(Rol.ADMINISTRADOR);
		String producto = "PanAdmin-" + UUID.randomUUID();
		Venta venta = crearVenta(cajero, EstadoVenta.REGISTRADA,
				crearProducto(producto, "HarinaAdmin-" + UUID.randomUUID()),
				BigDecimal.ZERO, new BigDecimal("10000"));
		MockHttpSession sesion = iniciarSesion(administrador);

		mockMvc.perform(get("/ventas/{id}/ticket", venta.getId()).session(sesion))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString(producto)));
	}

	@Test
	@DisplayName("AC-M10.29 una venta pendiente muestra mensaje claro y no un recibo")
	void pendiente() throws Exception {
		Usuario cajero = crearUsuario(Rol.CAJERO);
		String producto = "PanPendiente-" + UUID.randomUUID();
		Venta venta = crearVenta(cajero, EstadoVenta.PENDIENTE_AUTORIZACION,
				crearProducto(producto, "HarinaPendiente-" + UUID.randomUUID()),
				BigDecimal.ZERO, new BigDecimal("10000"));
		MockHttpSession sesion = iniciarSesion(cajero);

		mockMvc.perform(get("/ventas/{id}/ticket", venta.getId()).session(sesion))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("ticket solo está disponible para ventas registradas")))
				.andExpect(content().string(containsString("PENDIENTE_AUTORIZACION")))
				.andExpect(content().string(not(containsString(producto))))
				.andExpect(content().string(not(containsString("Gracias por su compra"))))
				.andExpect(content().string(not(containsString("data-ticket-imprimir"))));
	}

	@Test
	@DisplayName("AC-M10.29 una venta rechazada muestra mensaje claro y no un recibo")
	void rechazada() throws Exception {
		Usuario cajero = crearUsuario(Rol.CAJERO);
		String producto = "PanRechazada-" + UUID.randomUUID();
		Venta venta = crearVenta(cajero, EstadoVenta.RECHAZADA,
				crearProducto(producto, "HarinaRechazada-" + UUID.randomUUID()),
				BigDecimal.ZERO, new BigDecimal("10000"));
		MockHttpSession sesion = iniciarSesion(cajero);

		mockMvc.perform(get("/ventas/{id}/ticket", venta.getId()).session(sesion))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("ticket solo está disponible para ventas registradas")))
				.andExpect(content().string(containsString("RECHAZADA")))
				.andExpect(content().string(not(containsString(producto))));
	}

	@Test
	@DisplayName("AC-M10.31 los demás roles reciben 403 en la ruta del ticket")
	void otrosRoles403() throws Exception {
		Usuario cajero = crearUsuario(Rol.CAJERO);
		Venta venta = crearVenta(cajero, EstadoVenta.REGISTRADA,
				crearProducto("PanRoles-" + UUID.randomUUID(), "HarinaRoles-" + UUID.randomUUID()),
				BigDecimal.ZERO, new BigDecimal("10000"));
		for (Rol rol : List.of(Rol.COMPRADOR, Rol.ALMACENISTA, Rol.PANADERO)) {
			MockHttpSession sesion = iniciarSesion(crearUsuario(rol));
			mockMvc.perform(get("/ventas/{id}/ticket", venta.getId()).session(sesion))
					.andExpect(status().isForbidden());
		}
	}

	@Test
	@DisplayName("AC-M10.28 una venta inexistente devuelve 404")
	void noExiste() throws Exception {
		MockHttpSession sesion = iniciarSesion(crearUsuario(Rol.ADMINISTRADOR));
		mockMvc.perform(get("/ventas/{id}/ticket", 999999L).session(sesion))
				.andExpect(status().isNotFound());
	}

	@Test
	@DisplayName("AC-M10.27 el detalle de la venta enlaza al ticket imprimible")
	void detalleTieneBoton() throws Exception {
		Usuario cajero = crearUsuario(Rol.CAJERO);
		Venta venta = crearVenta(cajero, EstadoVenta.REGISTRADA,
				crearProducto("PanDetalle-" + UUID.randomUUID(), "HarinaDetalle-" + UUID.randomUUID()),
				BigDecimal.ZERO, new BigDecimal("10000"));
		MockHttpSession sesion = iniciarSesion(cajero);

		mockMvc.perform(get("/ventas/{id}", venta.getId()).session(sesion))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("Imprimir ticket")))
				.andExpect(content().string(containsString("/ventas/" + venta.getId() + "/ticket")))
				.andExpect(content().string(containsString("data-imprimir-ticket")));
	}
}
