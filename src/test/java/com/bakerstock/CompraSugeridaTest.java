package com.bakerstock;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import com.bakerstock.dominio.Categoria;
import com.bakerstock.dominio.DetalleOrdenCompra;
import com.bakerstock.dominio.EstadoOrdenCompra;
import com.bakerstock.dominio.Insumo;
import com.bakerstock.dominio.Lote;
import com.bakerstock.dominio.OrdenCompra;
import com.bakerstock.dominio.Proveedor;
import com.bakerstock.dominio.Rol;
import com.bakerstock.dominio.UnidadBase;
import com.bakerstock.dominio.Usuario;
import com.bakerstock.repositorio.EventoAuditoriaRepository;
import com.bakerstock.repositorio.InsumoRepository;
import com.bakerstock.repositorio.LoteRepository;
import com.bakerstock.repositorio.MovimientoInventarioRepository;
import com.bakerstock.repositorio.OrdenCompraRepository;
import com.bakerstock.repositorio.ProveedorRepository;
import com.bakerstock.repositorio.UsuarioRepository;
import com.bakerstock.web.Dinero;
import com.bakerstock.web.FormatoCantidad;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class CompraSugeridaTest {

	private static final String CLAVE = "ClaveSegura1*";
	private static final LocalDate HOY = LocalDate.now(ZoneId.of("America/Bogota"));

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private ApplicationContext contexto;

	@Autowired
	private UsuarioRepository usuarios;

	@Autowired
	private InsumoRepository insumos;

	@Autowired
	private LoteRepository lotes;

	@Autowired
	private ProveedorRepository proveedores;

	@Autowired
	private OrdenCompraRepository ordenes;

	@Autowired
	private MovimientoInventarioRepository movimientos;

	@Autowired
	private EventoAuditoriaRepository eventos;

	@Autowired
	private PasswordEncoder encoder;

	@Autowired
	private Dinero dinero;

	@BeforeEach
	void limpiarDatos() {
		movimientos.deleteAll();
		ordenes.deleteAll();
		lotes.deleteAll();
		insumos.deleteAll();
		proveedores.deleteAll();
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

	private MockHttpSession iniciarSesion(Rol rol) throws Exception {
		MvcResult login = mockMvc.perform(formLogin().user(crearUsuario(rol)).password(CLAVE))
				.andExpect(redirectedUrl("/"))
				.andReturn();
		return (MockHttpSession) login.getRequest().getSession(false);
	}

	private Insumo insumo(String nombre, String minimo) {
		Insumo insumo = new Insumo();
		insumo.setNombre(nombre + "-" + UUID.randomUUID());
		insumo.setUnidadBase(UnidadBase.G);
		insumo.setCategoria(Categoria.HARINAS);
		insumo.setStockMinimo(new BigDecimal(minimo));
		insumo.setActivo(true);
		return insumos.save(insumo);
	}

	private Proveedor proveedor(String nombre) {
		Proveedor proveedor = new Proveedor();
		proveedor.setNombre(nombre + "-" + UUID.randomUUID());
		proveedor.setNit(UUID.randomUUID().toString());
		proveedor.setActivo(true);
		return proveedores.save(proveedor);
	}

	private Lote lote(Insumo insumo, Proveedor proveedor, String cantidad, String costo, LocalDate recepcion) {
		Lote lote = new Lote();
		lote.setInsumo(insumo);
		lote.setProveedor(proveedor);
		lote.setNumeroLote("L-" + UUID.randomUUID());
		lote.setCantidadInicial(new BigDecimal(cantidad));
		lote.setCantidadActual(new BigDecimal(cantidad));
		lote.setCostoUnitario(new BigDecimal(costo));
		lote.setFechaRecepcion(recepcion);
		lote.setFechaVencimiento(HOY.plusDays(30));
		return lotes.save(lote);
	}

	private OrdenCompra orden(Insumo insumo, Proveedor proveedor, EstadoOrdenCompra estado) {
		Usuario creadaPor = usuarios.findByCorreoIgnoreCase(crearUsuario(Rol.COMPRADOR)).orElseThrow();
		OrdenCompra orden = new OrdenCompra();
		orden.setProveedor(proveedor);
		orden.setFecha(HOY);
		orden.setCreadaPor(creadaPor);
		orden.setEstado(estado);
		DetalleOrdenCompra detalle = new DetalleOrdenCompra();
		detalle.setOrdenCompra(orden);
		detalle.setInsumo(insumo);
		detalle.setCantidad(new BigDecimal("10"));
		detalle.setCostoUnitario(new BigDecimal("1.000"));
		orden.getDetalles().add(detalle);
		orden.recalcularMontoTotal();
		return ordenes.save(orden);
	}

	@Test
	@DisplayName("AC-M06.1: cantidad sugerida con factor 2 cuando el stock está en el mínimo")
	void cantidadConFactorDosYStockIgualAlMinimo() throws Exception {
		Proveedor proveedor = proveedor("Proveedor harinas");
		Insumo harina = insumo("Harina sugerida", "1000");
		lote(harina, proveedor, "1000", "2.000", HOY.minusDays(2));
		MockHttpSession sesion = iniciarSesion(Rol.COMPRADOR);

		mockMvc.perform(get("/compras/sugerida").session(sesion))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("Compra sugerida")))
				.andExpect(content().string(containsString(harina.getNombre())))
				.andExpect(content().string(containsString(FormatoCantidad.numero(new BigDecimal("1000")) + " g")));
	}

	@Test
	@DisplayName("AC-M06.2: stock 0 sin lotes se sugiere sin proveedor y con chip rojo")
	void stockCeroSinLotes() throws Exception {
		Insumo insumo = insumo("Azúcar sin lote", "500");
		MockHttpSession sesion = iniciarSesion(Rol.COMPRADOR);

		mockMvc.perform(get("/compras/sugerida").session(sesion))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString(insumo.getNombre())))
				.andExpect(content().string(containsString("Sin proveedor")))
				.andExpect(content().string(containsString("Elige proveedor al preparar la orden")))
				.andExpect(content().string(containsString("chip--rojo")))
				.andExpect(content().string(containsString(FormatoCantidad.numero(new BigDecimal("1000")) + " g")));
	}

	@Test
	@DisplayName("AC-M06.3: un insumo con mínimo 0 no se sugiere")
	void minimoCeroNoSeSugiere() throws Exception {
		Insumo insumo = insumo("Sal sin mínimo", "0");
		MockHttpSession sesion = iniciarSesion(Rol.COMPRADOR);

		mockMvc.perform(get("/compras/sugerida").session(sesion))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("No hay insumos para sugerir")))
				.andExpect(content().string(not(containsString(insumo.getNombre()))));
	}

	@Test
	@DisplayName("AC-M06.4: orden en curso marca y excluye; rechazada o recibida no bloquea")
	void ordenEnCursoMarcaYExcluye() throws Exception {
		Proveedor proveedor = proveedor("Proveedor surtido");
		Insumo enCurso = insumo("Insumo en curso", "100");
		lote(enCurso, proveedor, "50", "2.000", HOY.minusDays(2));
		OrdenCompra ordenPendiente = orden(enCurso, proveedor, EstadoOrdenCompra.PENDIENTE_AUTORIZACION);

		Insumo libre = insumo("Insumo libre", "200");
		lote(libre, proveedor, "50", "2.000", HOY.minusDays(2));

		Insumo rechazada = insumo("Insumo rechazado", "300");
		lote(rechazada, proveedor, "50", "2.000", HOY.minusDays(2));
		orden(rechazada, proveedor, EstadoOrdenCompra.RECHAZADA);

		Insumo recibida = insumo("Insumo recibido", "400");
		lote(recibida, proveedor, "50", "2.000", HOY.minusDays(2));
		orden(recibida, proveedor, EstadoOrdenCompra.RECIBIDA);

		MockHttpSession sesion = iniciarSesion(Rol.COMPRADOR);

		mockMvc.perform(get("/compras/sugerida").session(sesion))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString(enCurso.getNombre())))
				.andExpect(content().string(containsString("Ya hay una orden en curso (#" + ordenPendiente.getId() + ")")))
				.andExpect(content().string(not(containsString(FormatoCantidad.numero(new BigDecimal("150")) + " g"))))
				.andExpect(content().string(containsString(libre.getNombre())))
				.andExpect(content().string(containsString(FormatoCantidad.numero(new BigDecimal("350")) + " g")))
				.andExpect(content().string(containsString(rechazada.getNombre())))
				.andExpect(content().string(containsString(FormatoCantidad.numero(new BigDecimal("550")) + " g")))
				.andExpect(content().string(containsString(recibida.getNombre())))
				.andExpect(content().string(containsString(FormatoCantidad.numero(new BigDecimal("750")) + " g")));
	}

	@Test
	@DisplayName("AC-M06.5: stock 1 g por encima del mínimo no aparece")
	void stockUnGramaSobreElMinimoNoSeSugiere() throws Exception {
		Proveedor proveedor = proveedor("Proveedor mínimos");
		Insumo enMinimo = insumo("Harina en mínimo", "1000");
		lote(enMinimo, proveedor, "1000", "2.000", HOY.minusDays(2));
		Insumo porEncima = insumo("Harina por encima", "1000");
		lote(porEncima, proveedor, "1001", "2.000", HOY.minusDays(2));
		MockHttpSession sesion = iniciarSesion(Rol.COMPRADOR);

		mockMvc.perform(get("/compras/sugerida").session(sesion))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString(enMinimo.getNombre())))
				.andExpect(content().string(not(containsString(porEncima.getNombre()))));
	}

	@Test
	@DisplayName("AC-M06.6: agrupa por el proveedor del lote más reciente con costo y totales")
	void agrupaPorProveedorDelLoteMasReciente() throws Exception {
		Proveedor antiguo = proveedor("Proveedor antiguo");
		Proveedor reciente = proveedor("Proveedor reciente");
		Insumo insumo = insumo("Insumo dos proveedores", "500");
		lote(insumo, antiguo, "100", "1.500", HOY.minusDays(20));
		lote(insumo, reciente, "400", "3.200", HOY.minusDays(2));
		MockHttpSession sesion = iniciarSesion(Rol.COMPRADOR);

		mockMvc.perform(get("/compras/sugerida").session(sesion))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString(reciente.getNombre())))
				.andExpect(content().string(not(containsString(antiguo.getNombre()))))
				.andExpect(content().string(containsString(dinero.costo(new BigDecimal("3.200")))))
				.andExpect(content().string(containsString(dinero.pesos(new BigDecimal("1600")))));
	}

	@Test
	@DisplayName("AC-M06.7: redondea hacia arriba la cantidad sugerida")
	void redondeaHaciaArriba() throws Exception {
		Proveedor proveedor = proveedor("Proveedor redondeo");
		Insumo insumo = insumo("Insumo fraccionario", "500");
		lote(insumo, proveedor, "123.456", "3.200", HOY.minusDays(2));
		MockHttpSession sesion = iniciarSesion(Rol.COMPRADOR);

		mockMvc.perform(get("/compras/sugerida").session(sesion))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString(FormatoCantidad.numero(new BigDecimal("877")) + " g")))
				.andExpect(content().string(containsString(dinero.pesos(new BigDecimal("2806.40")))));
	}

	@Test
	@DisplayName("AC-M06.8: Preparar orden precarga el formulario sin guardar ninguna orden")
	void prepararOrdenPrecargaSinGuardar() throws Exception {
		Proveedor proveedor = proveedor("Proveedor precarga");
		Insumo insumo = insumo("Insumo precargado", "500");
		lote(insumo, proveedor, "100", "3.200", HOY.minusDays(2));
		MockHttpSession sesion = iniciarSesion(Rol.COMPRADOR);
		long ordenesAntes = ordenes.count();
		long eventosAntes = eventos.count();

		String urlPreparacion = "/compras/nueva?proveedorId=" + proveedor.getId()
				+ "&insumoId=" + insumo.getId()
				+ "&cantidad=900"
				+ "&costoUnitario=" + dinero.numeroPlano(new BigDecimal("3.200"));

		String htmlSugerencia = mockMvc.perform(get("/compras/sugerida").session(sesion))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("Preparar orden")))
				.andExpect(content().string(containsString("proveedorId=" + proveedor.getId())))
				.andExpect(content().string(containsString("insumoId=" + insumo.getId())))
				.andReturn().getResponse().getContentAsString();
		assertThat(htmlSugerencia).contains("cantidad=900");

		mockMvc.perform(get(urlPreparacion).session(sesion))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString(proveedor.getNombre())))
				.andExpect(content().string(containsString(insumo.getNombre())))
				.andExpect(content().string(containsString("value=\"900\"")))
				.andExpect(content().string(containsString("value=\"3.200\"")));

		assertThat(ordenes.count()).isEqualTo(ordenesAntes);
		assertThat(eventos.count()).isEqualTo(eventosAntes);
	}

	@Test
	@DisplayName("AC-M06.9: el Administrador consulta la sugerencia sin botón de preparación")
	void administradorSoloConsulta() throws Exception {
		Proveedor proveedor = proveedor("Proveedor consulta");
		Insumo insumo = insumo("Insumo consultado", "500");
		lote(insumo, proveedor, "100", "2.000", HOY.minusDays(2));
		MockHttpSession sesion = iniciarSesion(Rol.ADMINISTRADOR);

		mockMvc.perform(get("/compras/sugerida").session(sesion))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("Compra sugerida")))
				.andExpect(content().string(containsString(insumo.getNombre())))
				.andExpect(content().string(not(containsString("Preparar orden"))));
	}

	@Test
	@DisplayName("AC-M06.10: Almacenista, Panadero y Cajero reciben 403")
	void rolesSinPermiso() throws Exception {
		for (Rol rol : new Rol[] { Rol.ALMACENISTA, Rol.PANADERO, Rol.CAJERO }) {
			mockMvc.perform(get("/compras/sugerida").session(iniciarSesion(rol)))
					.andExpect(status().isForbidden())
					.andExpect(content().string(containsString("Acceso denegado")));
		}
	}

	@Test
	@DisplayName("AC-M06.11: estado vacío amable cuando no hay insumos bajo el mínimo")
	void estadoVacioAmable() throws Exception {
		MockHttpSession sesion = iniciarSesion(Rol.COMPRADOR);

		mockMvc.perform(get("/compras/sugerida").session(sesion))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("No hay insumos para sugerir")))
				.andExpect(content().string(not(containsString("Total estimado"))));
	}

	@Test
	@DisplayName("AC-M06.12: el factor objetivo configurable se aplica y redondea")
	void factorObjetivoTres() throws Exception {
		Proveedor proveedor = proveedor("Proveedor factor");
		Insumo insumo = insumo("Insumo factor", "500");
		lote(insumo, proveedor, "100", "2.000", HOY.minusDays(2));
		MockHttpSession sesion = iniciarSesion(Rol.COMPRADOR);
		Object controlador = contexto.getBean("compraSugeridaController");

		try {
			ReflectionTestUtils.setField(controlador, "factorObjetivo", new BigDecimal("3"));
			mockMvc.perform(get("/compras/sugerida").session(sesion))
					.andExpect(status().isOk())
					.andExpect(content().string(containsString(FormatoCantidad.numero(new BigDecimal("1400")) + " g")));
		} finally {
			ReflectionTestUtils.setField(controlador, "factorObjetivo", new BigDecimal("2"));
		}
	}

	@Test
	@DisplayName("AC-M06.9 y AC-M06.10: enlaces por rol en menú, dashboard y alertas")
	void enlacesPorRol() throws Exception {
		Proveedor proveedor = proveedor("Proveedor enlaces");
		Insumo insumo = insumo("Insumo enlaces", "500");
		lote(insumo, proveedor, "100", "2.000", HOY.minusDays(2));

		MockHttpSession comprador = iniciarSesion(Rol.COMPRADOR);
		mockMvc.perform(get("/compras/sugerida").session(comprador))
				.andExpect(content().string(containsString("Compra sugerida")));
		mockMvc.perform(get("/").session(comprador))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("Compra sugerida")));
		mockMvc.perform(get("/alertas").session(comprador))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("Compra sugerida")));

		MockHttpSession administrador = iniciarSesion(Rol.ADMINISTRADOR);
		mockMvc.perform(get("/alertas").session(administrador))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("Compra sugerida")));

		MockHttpSession almacenista = iniciarSesion(Rol.ALMACENISTA);
		mockMvc.perform(get("/alertas").session(almacenista))
				.andExpect(status().isOk())
				.andExpect(content().string(not(containsString("Compra sugerida"))));
	}
}
