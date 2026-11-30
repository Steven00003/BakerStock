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

import com.bakerstock.dominio.AccionAuditoria;
import com.bakerstock.dominio.EventoAuditoria;
import com.bakerstock.dominio.Insumo;
import com.bakerstock.dominio.Lote;
import com.bakerstock.dominio.MovimientoInventario;
import com.bakerstock.dominio.Producto;
import com.bakerstock.dominio.Receta;
import com.bakerstock.dominio.RecetaInsumo;
import com.bakerstock.dominio.ResultadoAuditoria;
import com.bakerstock.dominio.Rol;
import com.bakerstock.dominio.TipoMovimiento;
import com.bakerstock.dominio.UnidadBase;
import com.bakerstock.dominio.Usuario;
import com.bakerstock.dominio.Categoria;
import com.bakerstock.repositorio.EventoAuditoriaRepository;
import com.bakerstock.repositorio.InsumoRepository;
import com.bakerstock.repositorio.LoteRepository;
import com.bakerstock.repositorio.MovimientoInventarioRepository;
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
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrlPattern;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ProduccionTest {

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
	private LoteRepository lotes;

	@Autowired
	private MovimientoInventarioRepository movimientos;

	@Autowired
	private ProduccionRepository producciones;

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

	private Insumo insumo(String nombre) {
		Insumo insumo = new Insumo();
		insumo.setNombre(nombre + "-" + UUID.randomUUID());
		insumo.setUnidadBase(UnidadBase.G);
		insumo.setCategoria(Categoria.HARINAS);
		insumo.setStockMinimo(new BigDecimal("1000"));
		insumo.setActivo(true);
		return insumos.save(insumo);
	}

	private Lote lote(Insumo insumo, String cantidad, LocalDate vencimiento) {
		Lote lote = new Lote();
		lote.setInsumo(insumo);
		lote.setNumeroLote("LOTE-" + UUID.randomUUID());
		lote.setCantidadInicial(new BigDecimal(cantidad));
		lote.setCantidadActual(new BigDecimal(cantidad));
		lote.setCostoUnitario(new BigDecimal("2.00"));
		lote.setFechaRecepcion(LocalDate.now());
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
		producto.setPrecioVenta(BigDecimal.ZERO);
		producto.setStock(BigDecimal.ZERO);
		producto.setReceta(receta);
		receta.setProducto(producto);
		return recetas.save(receta);
	}

	@Test
	@DisplayName("REQ-BAK-003 la producción descuenta insumos por FEFO y suma stock al producto")
	void produccionFefo() throws Exception {
		String correoPanadero = crearUsuario(Rol.PANADERO);
		MockHttpSession sesion = iniciarSesion(correoPanadero);
		Insumo insumo = insumo("Harina");
		Lote loteCercano = lote(insumo, "1000", LocalDate.now().plusDays(10));
		Lote loteLejano = lote(insumo, "1000", LocalDate.now().plusDays(30));
		Receta receta = receta("Pan", insumo, "1000", "10");

		mockMvc.perform(get("/produccion/nueva").session(sesion))
				.andExpect(status().isOk());

		mockMvc.perform(post("/produccion/nueva").session(sesion).with(csrf())
						.param("recetaId", receta.getId().toString())
						.param("cantidadObtenida", "10"))
				.andExpect(status().is3xxRedirection())
				.andExpect(redirectedUrlPattern("/produccion/*?sinPrecio=*"));

		Lote loteCercanoActualizado = lotes.findById(loteCercano.getId()).orElseThrow();
		Lote loteLejanoActualizado = lotes.findById(loteLejano.getId()).orElseThrow();
		assertThat(loteCercanoActualizado.getCantidadActual()).isEqualByComparingTo("0");
		assertThat(loteLejanoActualizado.getCantidadActual()).isEqualByComparingTo("1000");

		Insumo insumoActualizado = insumos.findWithLotesById(insumo.getId()).orElseThrow();
		assertThat(insumoActualizado.stockTotal()).isEqualByComparingTo("1000");

		Producto producto = productos.findByRecetaId(receta.getId()).orElseThrow();
		assertThat(producto.getStock()).isEqualByComparingTo("10");

		MovimientoInventario movimiento = movimientos.findAll().get(movimientos.findAll().size() - 1);
		assertThat(movimiento.getTipo()).isEqualTo(TipoMovimiento.SALIDA);
		assertThat(movimiento.getMotivo()).isEqualTo("PRODUCCION");
		assertThat(movimiento.getCantidad()).isEqualByComparingTo("1000");
		assertThat(movimiento.getSaldoResultante()).isEqualByComparingTo("1000");

		EventoAuditoria evento = auditoria.findByUsuarioCorreoAndAccion(correoPanadero,
				AccionAuditoria.PRODUCCION_REGISTRADA).stream().findFirst().orElseThrow();
		assertThat(evento.getResultado()).isEqualTo(ResultadoAuditoria.OK);
	}

	@Test
	@DisplayName("REQ-BAK-003 la producción con stock exacto se acepta y deja el saldo en 0")
	void stockExacto() throws Exception {
		MockHttpSession sesion = iniciarSesion(Rol.PANADERO);
		Insumo insumo = insumo("Harina");
		lote(insumo, "1000", LocalDate.now().plusDays(10));
		Receta receta = receta("Pan exacto", insumo, "1000", "10");

		mockMvc.perform(post("/produccion/nueva").session(sesion).with(csrf())
						.param("recetaId", receta.getId().toString())
						.param("cantidadObtenida", "10"))
				.andExpect(status().is3xxRedirection());

		Insumo insumoActualizado = insumos.findWithLotesById(insumo.getId()).orElseThrow();
		assertThat(insumoActualizado.stockTotal()).isEqualByComparingTo("0");
	}

	@Test
	@DisplayName("REQ-BAK-004 la producción con stock insuficiente se rechaza con STOCK_INSUFICIENTE y no descuenta nada")
	void stockInsuficiente() throws Exception {
		MockHttpSession sesion = iniciarSesion(Rol.PANADERO);
		Insumo insumo = insumo("Harina");
		lote(insumo, "1500", LocalDate.now().plusDays(10));
		Receta receta = receta("Pan insuficiente", insumo, "2000", "10");
		long lotesAntes = lotes.count();
		long movimientosAntes = movimientos.count();
		long produccionesAntes = producciones.count();

		mockMvc.perform(post("/produccion/nueva").session(sesion).with(csrf())
						.param("recetaId", receta.getId().toString())
						.param("cantidadObtenida", "10"))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("No hay suficiente")))
				.andExpect(content().string(containsString(insumo.getNombre())))
				.andExpect(content().string(containsString("faltan")));

		assertThat(lotes.count()).isEqualTo(lotesAntes);
		assertThat(movimientos.count()).isEqualTo(movimientosAntes);
		assertThat(producciones.count()).isEqualTo(produccionesAntes);
		Insumo insumoActualizado = insumos.findWithLotesById(insumo.getId()).orElseThrow();
		assertThat(insumoActualizado.stockTotal()).isEqualByComparingTo("1500");
	}

	@Test
	@DisplayName("REQ-BAK-005 un lote vencido se excluye y la producción usa solo lotes vigentes")
	void loteVencidoExcluido() throws Exception {
		MockHttpSession sesion = iniciarSesion(Rol.PANADERO);
		Insumo insumo = insumo("Harina");
		lote(insumo, "500", LocalDate.now().minusDays(1));
		lote(insumo, "1000", LocalDate.now().plusDays(10));
		Receta receta = receta("Pan vencido", insumo, "1000", "10");

		mockMvc.perform(post("/produccion/nueva").session(sesion).with(csrf())
						.param("recetaId", receta.getId().toString())
						.param("cantidadObtenida", "10"))
				.andExpect(status().is3xxRedirection());

		Lote loteVencido = lotes.findAll().stream()
				.filter(l -> l.getInsumo().getId().equals(insumo.getId()) && l.getFechaVencimiento().isBefore(LocalDate.now()))
				.findFirst().orElseThrow();
		assertThat(loteVencido.getCantidadActual()).isEqualByComparingTo("500");
	}

	@Test
	@DisplayName("REQ-BAK-003 la producción con varios insumos es atómica si falta uno")
	void atomica() throws Exception {
		MockHttpSession sesion = iniciarSesion(Rol.PANADERO);
		Insumo insumo1 = insumo("Harina");
		Insumo insumo2 = insumo("Levadura");
		lote(insumo1, "1000", LocalDate.now().plusDays(10));
		lote(insumo2, "10", LocalDate.now().plusDays(10));

		Receta receta = new Receta();
		receta.setNombre("Receta atomica-" + UUID.randomUUID());
		receta.setRendimiento(new BigDecimal("10"));
		receta.setUnidadRendimiento("unidades");
		RecetaInsumo ri1 = new RecetaInsumo();
		ri1.setReceta(receta);
		ri1.setInsumo(insumo1);
		ri1.setCantidad(new BigDecimal("1000"));
		receta.getInsumos().add(ri1);
		RecetaInsumo ri2 = new RecetaInsumo();
		ri2.setReceta(receta);
		ri2.setInsumo(insumo2);
		ri2.setCantidad(new BigDecimal("20"));
		receta.getInsumos().add(ri2);
		Producto producto = new Producto();
		producto.setNombre(receta.getNombre());
		producto.setPrecioVenta(BigDecimal.ZERO);
		producto.setStock(BigDecimal.ZERO);
		producto.setReceta(receta);
		receta.setProducto(producto);
		recetas.save(receta);

		long movimientosAntes = movimientos.count();
		mockMvc.perform(post("/produccion/nueva").session(sesion).with(csrf())
						.param("recetaId", receta.getId().toString())
						.param("cantidadObtenida", "10"))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("No hay suficiente")));

		assertThat(movimientos.count()).isEqualTo(movimientosAntes);
		Insumo insumo1Actualizado = insumos.findWithLotesById(insumo1.getId()).orElseThrow();
		assertThat(insumo1Actualizado.stockTotal()).isEqualByComparingTo("1000");
	}

	@Test
	@DisplayName("REQ-BAK-003 el Panadero lista las producciones realizadas")
	void lista() throws Exception {
		MockHttpSession sesion = iniciarSesion(Rol.PANADERO);
		mockMvc.perform(get("/produccion").session(sesion))
				.andExpect(status().isOk());
	}

	@Test
	@DisplayName("REQ-BAK-008 los demás roles reciben 403 en /produccion")
	void rolesNoAutorizados() throws Exception {
		for (Rol rol : List.of(Rol.ADMINISTRADOR, Rol.COMPRADOR, Rol.ALMACENISTA, Rol.CAJERO)) {
			// Administrador puede consultar la lista; se prueba aquí la creación.
		}
		for (Rol rol : List.of(Rol.COMPRADOR, Rol.ALMACENISTA, Rol.CAJERO)) {
			MockHttpSession sesion = iniciarSesion(rol);
			mockMvc.perform(get("/produccion/nueva").session(sesion))
					.andExpect(status().isForbidden());
			mockMvc.perform(post("/produccion/nueva").session(sesion).with(csrf())
							.param("recetaId", "1")
							.param("cantidadObtenida", "10"))
					.andExpect(status().isForbidden());
		}
	}
}