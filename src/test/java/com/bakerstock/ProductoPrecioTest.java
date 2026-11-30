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
import com.bakerstock.repositorio.InsumoRepository;
import com.bakerstock.repositorio.ProductoRepository;
import com.bakerstock.repositorio.RecetaRepository;
import com.bakerstock.repositorio.UsuarioRepository;
import com.bakerstock.repositorio.EventoAuditoriaRepository;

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
class ProductoPrecioTest {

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
	@DisplayName("HU-15 el Administrador lista productos y fija un precio mayor que 0")
	void precioCorrecto() throws Exception {
		String correoAdmin = crearUsuario(Rol.ADMINISTRADOR);
		MockHttpSession sesion = iniciarSesion(correoAdmin);
		Producto producto = producto("Pan", new BigDecimal("0"), new BigDecimal("20"));

		mockMvc.perform(get("/productos").session(sesion))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString(producto.getNombre())));

		mockMvc.perform(get("/productos/" + producto.getId() + "/precio").session(sesion))
				.andExpect(status().isOk());

		mockMvc.perform(post("/productos/" + producto.getId() + "/precio").session(sesion).with(csrf())
						.param("precioVenta", "2000"))
				.andExpect(status().is3xxRedirection());

		Producto actualizado = productos.findById(producto.getId()).orElseThrow();
		assertThat(actualizado.getPrecioVenta()).isEqualByComparingTo("2000");

		EventoAuditoria evento = auditoria.findByUsuarioCorreoAndAccion(correoAdmin,
				AccionAuditoria.PRECIO_PRODUCTO_ACTUALIZADO).stream().findFirst().orElseThrow();
		assertThat(evento.getResultado()).isEqualTo(ResultadoAuditoria.OK);
		assertThat(evento.getDetalle()).contains("0");
		assertThat(evento.getDetalle()).contains("2000");
	}

	@Test
	@DisplayName("HU-15 un precio 0 se rechaza y no cambia el precio")
	void precioCero() throws Exception {
		MockHttpSession sesion = iniciarSesion(Rol.ADMINISTRADOR);
		Producto producto = producto("Pan", new BigDecimal("1000"), new BigDecimal("20"));

		mockMvc.perform(post("/productos/" + producto.getId() + "/precio").session(sesion).with(csrf())
						.param("precioVenta", "0"))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("El precio de venta debe ser mayor que 0")));

		Producto actualizado = productos.findById(producto.getId()).orElseThrow();
		assertThat(actualizado.getPrecioVenta()).isEqualByComparingTo("1000");
	}

	@Test
	@DisplayName("M11 un precio con decimales se rechaza")
	void precioDecimal() throws Exception {
		MockHttpSession sesion = iniciarSesion(Rol.ADMINISTRADOR);
		Producto producto = producto("Pan", new BigDecimal("1000"), new BigDecimal("20"));

		mockMvc.perform(post("/productos/" + producto.getId() + "/precio").session(sesion).with(csrf())
						.param("precioVenta", "1500.50"))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("El precio debe ser un número entero de pesos, sin decimales")));

		Producto actualizado = productos.findById(producto.getId()).orElseThrow();
		assertThat(actualizado.getPrecioVenta()).isEqualByComparingTo("1000");
	}

	@Test
	@DisplayName("HU-15 solo el Administrador fija el precio")
	void precioPorRol() throws Exception {
		Producto producto = producto("Pan", new BigDecimal("1000"), new BigDecimal("20"));
		for (Rol rol : List.of(Rol.PANADERO, Rol.CAJERO, Rol.COMPRADOR, Rol.ALMACENISTA)) {
			MockHttpSession sesion = iniciarSesion(rol);
			mockMvc.perform(get("/productos/" + producto.getId() + "/precio").session(sesion))
					.andExpect(status().isForbidden());
			mockMvc.perform(post("/productos/" + producto.getId() + "/precio").session(sesion).with(csrf())
							.param("precioVenta", "2000"))
					.andExpect(status().isForbidden());
		}
	}

	@Test
	@DisplayName("HU-15 los roles autorizados consultan productos")
	void consultaProductosPorRol() throws Exception {
		for (Rol rol : List.of(Rol.ADMINISTRADOR, Rol.PANADERO, Rol.CAJERO)) {
			MockHttpSession sesion = iniciarSesion(rol);
			mockMvc.perform(get("/productos").session(sesion))
					.andExpect(status().isOk());
		}
		for (Rol rol : List.of(Rol.COMPRADOR, Rol.ALMACENISTA)) {
			MockHttpSession sesion = iniciarSesion(rol);
			mockMvc.perform(get("/productos").session(sesion))
					.andExpect(status().isForbidden());
		}
	}
}