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

import com.bakerstock.dominio.Insumo;
import com.bakerstock.dominio.Lote;
import com.bakerstock.dominio.Producto;
import com.bakerstock.dominio.Receta;
import com.bakerstock.dominio.RecetaInsumo;
import com.bakerstock.dominio.Rol;
import com.bakerstock.dominio.UnidadBase;
import com.bakerstock.dominio.Usuario;
import com.bakerstock.dominio.Categoria;
import com.bakerstock.dominio.Produccion;
import com.bakerstock.repositorio.InsumoRepository;
import com.bakerstock.repositorio.LoteRepository;
import com.bakerstock.repositorio.ProduccionRepository;
import com.bakerstock.repositorio.ProductoRepository;
import com.bakerstock.repositorio.RecetaRepository;
import com.bakerstock.repositorio.UsuarioRepository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class CostoProduccionTest {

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
	private RecetaRepository recetas;

	@Autowired
	private ProductoRepository productos;

	@Autowired
	private ProduccionRepository producciones;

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

	private Insumo insumo(String nombre) {
		Insumo insumo = new Insumo();
		insumo.setNombre(nombre + "-" + UUID.randomUUID());
		insumo.setUnidadBase(UnidadBase.G);
		insumo.setCategoria(Categoria.HARINAS);
		insumo.setStockMinimo(new BigDecimal("1000"));
		insumo.setActivo(true);
		return insumos.save(insumo);
	}

	private Lote lote(Insumo insumo, String cantidad, BigDecimal costo, LocalDate vencimiento) {
		Lote lote = new Lote();
		lote.setInsumo(insumo);
		lote.setNumeroLote("L-" + UUID.randomUUID());
		lote.setCantidadInicial(new BigDecimal(cantidad));
		lote.setCantidadActual(new BigDecimal(cantidad));
		lote.setCostoUnitario(costo);
		lote.setFechaRecepcion(LocalDate.now().minusDays(10));
		lote.setFechaVencimiento(vencimiento);
		return lotes.save(lote);
	}

	private Receta receta(String nombre, Insumo insumo, String cantidadInsumo, String rendimiento) {
		Receta receta = new Receta();
		receta.setNombre(nombre + "-" + UUID.randomUUID());
		receta.setRendimiento(new BigDecimal(rendimiento));
		receta.setUnidadRendimiento("unidades");
		RecetaInsumo ri = new RecetaInsumo();
		ri.setReceta(receta);
		ri.setInsumo(insumo);
		ri.setCantidad(new BigDecimal(cantidadInsumo));
		receta.getInsumos().add(ri);

		Producto producto = new Producto();
		producto.setNombre(receta.getNombre());
		producto.setPrecioVenta(new BigDecimal("2000"));
		producto.setStock(BigDecimal.ZERO);
		producto.setReceta(receta);
		receta.setProducto(producto);
		return recetas.save(receta);
	}

	@Test
	@DisplayName("AC-011.1 una producción con 1000 g a 3,20 y 20 g a 40, con 10 unidades, tiene costo total 4000 y unitario 400")
	void costoAc0111() throws Exception {
		MockHttpSession sesion = iniciarSesion(Rol.PANADERO);
		Insumo harina = insumo("Harina");
		Insumo levadura = insumo("Levadura");
		lote(harina, "1000", new BigDecimal("3.20"), LocalDate.now().plusDays(10));
		lote(levadura, "20", new BigDecimal("40.00"), LocalDate.now().plusDays(10));

		Receta receta = new Receta();
		receta.setNombre("Pan costo-" + UUID.randomUUID());
		receta.setRendimiento(new BigDecimal("10"));
		receta.setUnidadRendimiento("unidades");
		RecetaInsumo ri1 = new RecetaInsumo();
		ri1.setReceta(receta);
		ri1.setInsumo(harina);
		ri1.setCantidad(new BigDecimal("1000"));
		receta.getInsumos().add(ri1);
		RecetaInsumo ri2 = new RecetaInsumo();
		ri2.setReceta(receta);
		ri2.setInsumo(levadura);
		ri2.setCantidad(new BigDecimal("20"));
		receta.getInsumos().add(ri2);
		Producto producto = new Producto();
		producto.setNombre(receta.getNombre());
		producto.setPrecioVenta(new BigDecimal("2000"));
		producto.setStock(BigDecimal.ZERO);
		producto.setReceta(receta);
		receta.setProducto(producto);
		recetas.save(receta);

		mockMvc.perform(post("/produccion/nueva").session(sesion).with(csrf())
						.param("recetaId", receta.getId().toString())
						.param("cantidadObtenida", "10"))
				.andExpect(status().is3xxRedirection());

		Produccion produccion = producciones.findAllByOrderByFechaDescIdDesc().get(0);
		assertThat(produccion.getCostoTotal()).isEqualByComparingTo("4000");
		assertThat(produccion.getCostoUnitario()).isEqualByComparingTo("400");
	}

	@Test
	@DisplayName("HU-17 el consumo que cruza dos lotes de distinto costo acumula el costo correcto")
	void costoCruzaLotes() throws Exception {
		MockHttpSession sesion = iniciarSesion(Rol.PANADERO);
		Insumo insumo = insumo("Harina");
		lote(insumo, "600", new BigDecimal("3.00"), LocalDate.now().plusDays(5));
		lote(insumo, "600", new BigDecimal("4.00"), LocalDate.now().plusDays(10));
		Receta receta = receta("Pan cruce", insumo, "1000", "10");

		mockMvc.perform(post("/produccion/nueva").session(sesion).with(csrf())
						.param("recetaId", receta.getId().toString())
						.param("cantidadObtenida", "10"))
				.andExpect(status().is3xxRedirection());

		Produccion produccion = producciones.findAllByOrderByFechaDescIdDesc().get(0);
		assertThat(produccion.getCostoTotal()).isEqualByComparingTo("3400");
		assertThat(produccion.getCostoUnitario()).isEqualByComparingTo("340");
	}

	@Test
	@DisplayName("HU-17 una producción que consume exactamente un lote guarda el costo de ese lote")
	void costoLoteCompleto() throws Exception {
		MockHttpSession sesion = iniciarSesion(Rol.PANADERO);
		Insumo insumo = insumo("Harina");
		lote(insumo, "1000", new BigDecimal("2.50"), LocalDate.now().plusDays(10));
		Receta receta = receta("Pan lote", insumo, "1000", "10");

		mockMvc.perform(post("/produccion/nueva").session(sesion).with(csrf())
						.param("recetaId", receta.getId().toString())
						.param("cantidadObtenida", "10"))
				.andExpect(status().is3xxRedirection());

		Produccion produccion = producciones.findAllByOrderByFechaDescIdDesc().get(0);
		assertThat(produccion.getCostoTotal()).isEqualByComparingTo("2500");
		assertThat(produccion.getCostoUnitario()).isEqualByComparingTo("250");
	}

	@Test
	@DisplayName("HU-17 la producción rechazada por faltante no guarda costo ni cambia stock")
	void rechazadaSinCosto() throws Exception {
		MockHttpSession sesion = iniciarSesion(Rol.PANADERO);
		Insumo insumo = insumo("Harina");
		lote(insumo, "1500", new BigDecimal("2.50"), LocalDate.now().plusDays(10));
		Receta receta = receta("Pan rechazado", insumo, "2000", "10");
		long produccionesAntes = producciones.count();

		mockMvc.perform(post("/produccion/nueva").session(sesion).with(csrf())
						.param("recetaId", receta.getId().toString())
						.param("cantidadObtenida", "10"))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("No hay suficiente")));

		assertThat(producciones.count()).isEqualTo(produccionesAntes);
		Insumo insumoActualizado = insumos.findWithLotesById(insumo.getId()).orElseThrow();
		assertThat(insumoActualizado.stockTotal()).isEqualByComparingTo("1500");
	}

	@Test
	@DisplayName("HU-17 GET /produccion/{id} muestra el desglose por insumo y lote")
	void detalleProduccion() throws Exception {
		MockHttpSession sesion = iniciarSesion(Rol.PANADERO);
		Insumo insumo = insumo("Harina");
		Lote lote = lote(insumo, "1000", new BigDecimal("3.20"), LocalDate.now().plusDays(10));
		Receta receta = receta("Pan detalle", insumo, "1000", "10");

		mockMvc.perform(post("/produccion/nueva").session(sesion).with(csrf())
						.param("recetaId", receta.getId().toString())
						.param("cantidadObtenida", "10"))
				.andExpect(status().is3xxRedirection());

		Produccion produccion = producciones.findAllByOrderByFechaDescIdDesc().get(0);
		mockMvc.perform(get("/produccion/" + produccion.getId()).session(sesion))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString(lote.getNumeroLote())))
				.andExpect(content().string(containsString("3.20")))
				.andExpect(content().string(containsString("400")));
	}

	@Test
	@DisplayName("HU-17 el detalle de la receta muestra el costo por unidad de la última producción")
	void costoEnReceta() throws Exception {
		MockHttpSession sesion = iniciarSesion(Rol.PANADERO);
		Insumo insumo = insumo("Harina");
		lote(insumo, "1000", new BigDecimal("3.20"), LocalDate.now().plusDays(10));
		Receta receta = receta("Pan receta", insumo, "1000", "10");

		mockMvc.perform(post("/produccion/nueva").session(sesion).with(csrf())
						.param("recetaId", receta.getId().toString())
						.param("cantidadObtenida", "10"))
				.andExpect(status().is3xxRedirection());

		mockMvc.perform(get("/recetas/" + receta.getId()).session(sesion))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("400")));
	}

	@Test
	@DisplayName("HU-17 el listado de productos muestra costo y margen solo a Administrador y Panadero")
	void costoEnProductos() throws Exception {
		MockHttpSession sesionPanadero = iniciarSesion(Rol.PANADERO);
		Insumo insumo = insumo("Harina");
		lote(insumo, "1000", new BigDecimal("3.20"), LocalDate.now().plusDays(10));
		Receta receta = receta("Pan producto", insumo, "1000", "10");
		mockMvc.perform(post("/produccion/nueva").session(sesionPanadero).with(csrf())
						.param("recetaId", receta.getId().toString())
						.param("cantidadObtenida", "10"))
				.andExpect(status().is3xxRedirection());

		Producto producto = productos.findByReceta(receta).orElseThrow();
		mockMvc.perform(get("/productos").session(sesionPanadero))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString(producto.getNombre())))
				.andExpect(content().string(containsString("400")));

		MockHttpSession sesionCajero = iniciarSesion(Rol.CAJERO);
		mockMvc.perform(get("/productos").session(sesionCajero))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString(producto.getNombre())))
				.andExpect(content().string(org.hamcrest.Matchers.not(containsString("Margen"))));
	}

	@Test
	@DisplayName("HU-17 los demás roles reciben 403 en /produccion/{id}")
	void rolesNoAutorizadosDetalle() throws Exception {
		for (Rol rol : List.of(Rol.COMPRADOR, Rol.ALMACENISTA, Rol.CAJERO)) {
			MockHttpSession sesion = iniciarSesion(rol);
			mockMvc.perform(get("/produccion/1").session(sesion))
					.andExpect(status().isForbidden());
		}
	}
}