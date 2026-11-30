package com.bakerstock;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import com.bakerstock.dominio.Categoria;
import com.bakerstock.dominio.ConteoFisico;
import com.bakerstock.dominio.Insumo;
import com.bakerstock.dominio.Lote;
import com.bakerstock.dominio.MovimientoInventario;
import com.bakerstock.dominio.Produccion;
import com.bakerstock.dominio.Proveedor;
import com.bakerstock.dominio.Receta;
import com.bakerstock.dominio.RecetaInsumo;
import com.bakerstock.dominio.Rol;
import com.bakerstock.dominio.TipoMovimiento;
import com.bakerstock.dominio.UnidadBase;
import com.bakerstock.dominio.Usuario;
import com.bakerstock.repositorio.ConteoFisicoRepository;
import com.bakerstock.repositorio.InsumoRepository;
import com.bakerstock.repositorio.LoteRepository;
import com.bakerstock.repositorio.MovimientoInventarioRepository;
import com.bakerstock.repositorio.OrdenCompraRepository;
import com.bakerstock.repositorio.ProduccionRepository;
import com.bakerstock.repositorio.ProveedorRepository;
import com.bakerstock.repositorio.RecetaRepository;
import com.bakerstock.repositorio.UsuarioRepository;
import com.bakerstock.web.Dinero;
import com.bakerstock.web.FormatoCantidad;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class TrazabilidadLoteTest {

	private static final String CLAVE = "ClaveSegura1*";
	private static final LocalDate HOY = LocalDate.now(ZoneId.of("America/Bogota"));

	private final List<Long> recetasCreadas = new ArrayList<>();

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private ApplicationContext contexto;

	@Autowired
	private UsuarioRepository usuarios;

	@Autowired
	private ProveedorRepository proveedores;

	@Autowired
	private InsumoRepository insumos;

	@Autowired
	private LoteRepository lotes;

	@Autowired
	private MovimientoInventarioRepository movimientos;

	@Autowired
	private OrdenCompraRepository ordenes;

	@Autowired
	private RecetaRepository recetas;

	@Autowired
	private ProduccionRepository producciones;

	@Autowired
	private ConteoFisicoRepository conteos;

	@Autowired
	private PasswordEncoder encoder;

	@Autowired
	private Dinero dinero;

	@Autowired
	private JdbcTemplate jdbcTemplate;

	@BeforeEach
	void limpiarDatos() {
		for (Long idReceta : recetasCreadas) {
			jdbcTemplate.update("delete from receta_insumo where receta_id = ?", idReceta);
			recetas.deleteById(idReceta);
		}
		recetasCreadas.clear();
		movimientos.deleteAll();
		producciones.deleteAll();
		conteos.deleteAll();
		lotes.deleteAll();
		ordenes.deleteAll();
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

	private Usuario usuario(Rol rol) {
		return usuarios.findByCorreoIgnoreCase(crearUsuario(rol)).orElseThrow();
	}

	private MockHttpSession iniciarSesion(Rol rol) throws Exception {
		MvcResult login = mockMvc.perform(formLogin().user(crearUsuario(rol)).password(CLAVE))
				.andExpect(redirectedUrl("/"))
				.andReturn();
		return (MockHttpSession) login.getRequest().getSession(false);
	}

	private Insumo insumo(String nombre) {
		Insumo insumo = new Insumo();
		insumo.setNombre(nombre + "-" + UUID.randomUUID());
		insumo.setUnidadBase(UnidadBase.G);
		insumo.setCategoria(Categoria.HARINAS);
		insumo.setStockMinimo(new BigDecimal("100"));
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

	private Lote lote(Insumo insumo, Proveedor proveedor, String cantidad, String costo) {
		Lote lote = new Lote();
		lote.setInsumo(insumo);
		lote.setProveedor(proveedor);
		lote.setNumeroLote("L-" + UUID.randomUUID());
		lote.setCantidadInicial(new BigDecimal(cantidad));
		lote.setCantidadActual(new BigDecimal(cantidad));
		lote.setCostoUnitario(new BigDecimal(costo));
		lote.setFechaRecepcion(HOY.minusDays(10));
		lote.setFechaVencimiento(HOY.plusDays(20));
		return lotes.save(lote);
	}

	private MovimientoInventario movimiento(Lote lote, TipoMovimiento tipo, String motivo,
			String cantidad, String referencia, LocalDateTime fecha) {
		MovimientoInventario movimiento = new MovimientoInventario();
		movimiento.setInsumo(lote.getInsumo());
		movimiento.setLote(lote);
		movimiento.setTipo(tipo);
		movimiento.setMotivo(motivo);
		movimiento.setCantidad(new BigDecimal(cantidad));
		movimiento.setSaldoResultante(new BigDecimal(cantidad));
		movimiento.setFecha(fecha);
		movimiento.setReferencia(referencia);
		movimiento.setUsuario(usuario(Rol.ALMACENISTA));
		return movimientos.save(movimiento);
	}

	private Receta receta(String nombre) {
		Receta receta = new Receta();
		receta.setNombre(nombre + "-" + UUID.randomUUID());
		receta.setRendimiento(new BigDecimal("1"));
		receta.setUnidadRendimiento("unidad");
		RecetaInsumo renglon = new RecetaInsumo();
		renglon.setReceta(receta);
		renglon.setInsumo(insumo("Insumo de receta"));
		renglon.setCantidad(new BigDecimal("100"));
		receta.getInsumos().add(renglon);
		Receta guardada = recetas.save(receta);
		recetasCreadas.add(guardada.getId());
		return guardada;
	}

	private Produccion produccion(Receta receta, String obtenida, LocalDate fecha) {
		Produccion produccion = new Produccion();
		produccion.setReceta(receta);
		produccion.setCantidadObtenida(new BigDecimal(obtenida));
		produccion.setFecha(fecha);
		produccion.setUsuario(usuario(Rol.PANADERO));
		return producciones.save(produccion);
	}

	private ConteoFisico conteo(Insumo insumo, String diferencia) {
		ConteoFisico conteo = new ConteoFisico();
		conteo.setInsumo(insumo);
		conteo.setCantidadSistema(new BigDecimal("1000"));
		conteo.setCantidadContada(new BigDecimal("1000").add(new BigDecimal(diferencia)));
		conteo.setDiferencia(new BigDecimal(diferencia));
		conteo.setFecha(HOY.minusDays(2));
		conteo.setUsuario(usuario(Rol.ALMACENISTA));
		return conteos.save(conteo);
	}

	@Test
	@DisplayName("AC-M08.6 ◆ lote sin movimientos muestra encabezado y estado vacío")
	void loteSinMovimientos() throws Exception {
		Proveedor proveedor = proveedor("Proveedor sin movimientos");
		Insumo insumo = insumo("Harina sin movimientos");
		Lote lote = lote(insumo, proveedor, "400", "2.000");
		MockHttpSession sesion = iniciarSesion(Rol.ALMACENISTA);

		mockMvc.perform(get("/lotes/" + lote.getId() + "/trazabilidad").session(sesion))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("Trazabilidad del lote")))
				.andExpect(content().string(containsString(insumo.getNombre())))
				.andExpect(content().string(containsString(lote.getNumeroLote())))
				.andExpect(content().string(containsString(proveedor.getNombre())))
				.andExpect(content().string(containsString(FormatoCantidad.fecha(lote.getFechaRecepcion()))))
				.andExpect(content().string(containsString(FormatoCantidad.fecha(lote.getFechaVencimiento()))))
				.andExpect(content().string(containsString(FormatoCantidad.numero(new BigDecimal("400")) + " g")))
				.andExpect(content().string(containsString(dinero.costo(new BigDecimal("2.000")))))
				.andExpect(content().string(containsString("No hay movimientos para este lote")))
				.andExpect(content().string(not(containsString("Producciones que usaron este lote"))));
	}

	@Test
	@DisplayName("AC-M08.1 recepción con orden de compra, proveedor, cantidad, costo y enlace")
	void loteRecibidoPorOrden() throws Exception {
		Insumo insumo = insumo("Harina recibida");
		MockHttpSession comprador = iniciarSesion(Rol.COMPRADOR);
		Proveedor proveedor = proveedor("Proveedor recepcion");
		MvcResult creacion = mockMvc.perform(post("/compras/nueva").session(comprador).with(csrf())
						.param("proveedorId", proveedor.getId().toString())
						.param("fecha", HOY.toString())
						.param("detalles[0].insumoId", insumo.getId().toString())
						.param("detalles[0].cantidad", "1000")
						.param("detalles[0].costoUnitario", "2.00"))
				.andExpect(status().is3xxRedirection())
				.andReturn();
		Long ordenId = Long.valueOf(creacion.getResponse().getRedirectedUrl()
				.substring(creacion.getResponse().getRedirectedUrl().lastIndexOf('/') + 1));
		mockMvc.perform(post("/compras/" + ordenId + "/autorizacion").session(iniciarSesion(Rol.ADMINISTRADOR))
				.with(csrf()).param("decision", "AUTORIZAR"))
				.andExpect(status().is3xxRedirection());

		MockHttpSession almacenista = iniciarSesion(Rol.ALMACENISTA);
		mockMvc.perform(post("/compras/" + ordenId + "/recepcion").session(almacenista).with(csrf())
						.param("detalles[0].cantidad", "1000")
						.param("detalles[0].costoUnitario", "2.00")
						.param("detalles[0].fechaVencimiento", HOY.plusDays(20).toString()))
				.andExpect(status().is3xxRedirection());
		Lote lote = lotes.findAll().stream()
				.filter(l -> l.getInsumo().getId().equals(insumo.getId()))
				.findFirst().orElseThrow();

		mockMvc.perform(get("/lotes/" + lote.getId() + "/trazabilidad").session(almacenista))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("Recepción de compra")))
				.andExpect(content().string(containsString(proveedor.getNombre())))
				.andExpect(content().string(containsString("Ver orden #" + ordenId)))
				.andExpect(content().string(containsString("/compras/" + ordenId)))
				.andExpect(content().string(containsString("Saldo: " + FormatoCantidad.numero(new BigDecimal("1000")) + " g")));
	}

	@Test
	@DisplayName("AC-M08.2, AC-M08.4 y AC-M08.10 varias producciones con saldos y total consumido")
	void loteConsumidoPorVariasProducciones() throws Exception {
		Insumo insumo = insumo("Harina consumida");
		Lote lote = lote(insumo, proveedor("Proveedor consumos"), "1000", "2.000");
		movimiento(lote, TipoMovimiento.ENTRADA, "SALDO_INICIAL", "1000", "SALDO_INICIAL",
				HOY.minusDays(5).atStartOfDay());
		Receta primera = receta("Pan francés");
		Receta segunda = receta("Pan integral");
		Produccion p1 = produccion(primera, "20", HOY.minusDays(3));
		Produccion p2 = produccion(segunda, "30", HOY.minusDays(1));
		movimiento(lote, TipoMovimiento.SALIDA, "PRODUCCION", "200", "PRODUCCION:" + p1.getId(),
				HOY.minusDays(3).atTime(10, 0));
		movimiento(lote, TipoMovimiento.SALIDA, "PRODUCCION", "300", "PRODUCCION:" + p2.getId(),
				HOY.minusDays(1).atTime(10, 0));
		lote.setCantidadActual(new BigDecimal("500"));
		lotes.save(lote);
		MockHttpSession sesion = iniciarSesion(Rol.ALMACENISTA);

		mockMvc.perform(get("/lotes/" + lote.getId() + "/trazabilidad").session(sesion))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("Producción")))
				.andExpect(content().string(containsString(primera.getNombre())))
				.andExpect(content().string(containsString(segunda.getNombre())))
				.andExpect(content().string(containsString("/produccion/" + p1.getId())))
				.andExpect(content().string(containsString("/produccion/" + p2.getId())))
				.andExpect(content().string(containsString("Saldo: " + FormatoCantidad.numero(new BigDecimal("800")) + " g")))
				.andExpect(content().string(containsString("Saldo: " + FormatoCantidad.numero(new BigDecimal("500")) + " g")))
				.andExpect(content().string(containsString("Producciones que usaron este lote")))
				.andExpect(content().string(containsString("Total consumido")))
				.andExpect(content().string(containsString(FormatoCantidad.numero(new BigDecimal("500")) + " g")))
				.andExpect(content().string(containsString("Unidades obtenidas")))
				.andExpect(content().string(containsString(dinero.costo(new BigDecimal("2.000")))));
	}

	@Test
	@DisplayName("AC-M08.3 ajuste de conteo y retiro por vencimiento con enlace al conteo")
	void loteConConteoYRetiro() throws Exception {
		Insumo insumo = insumo("Harina ajustada");
		Lote lote = lote(insumo, proveedor("Proveedor ajustes"), "1000", "2.000");
		movimiento(lote, TipoMovimiento.ENTRADA, "SALDO_INICIAL", "1000", "SALDO_INICIAL",
				HOY.minusDays(5).atStartOfDay());
		ConteoFisico conteo = conteo(insumo, "-100");
		movimiento(lote, TipoMovimiento.AJUSTE, "CONTEO", "100", "CONTEO:" + conteo.getId(),
				HOY.minusDays(2).atTime(9, 0));
		movimiento(lote, TipoMovimiento.AJUSTE, "RETIRO", "200", "CAUSA:VENCIMIENTO",
				HOY.minusDays(1).atTime(9, 0));
		lote.setCantidadActual(new BigDecimal("700"));
		lotes.save(lote);
		MockHttpSession sesion = iniciarSesion(Rol.ADMINISTRADOR);

		mockMvc.perform(get("/lotes/" + lote.getId() + "/trazabilidad").session(sesion))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("Ajuste de conteo")))
				.andExpect(content().string(containsString("Ver conteo #" + conteo.getId())))
				.andExpect(content().string(containsString("/inventario/conteos/" + conteo.getId())))
				.andExpect(content().string(containsString("Retiro por vencimiento")))
				.andExpect(content().string(containsString("Saldo: " + FormatoCantidad.numero(new BigDecimal("900")) + " g")))
				.andExpect(content().string(containsString("Saldo: " + FormatoCantidad.numero(new BigDecimal("700")) + " g")))
				.andExpect(content().string(containsString("chip--ambar")))
				.andExpect(content().string(containsString("chip--rojo")));
	}

	@Test
	@DisplayName("AC-M08.5 ◆ saldo inicial del seeder se muestra sin orden de compra")
	void saldoInicialSinOrden() throws Exception {
		Insumo insumo = insumo("Harina sembrada");
		Lote lote = lote(insumo, proveedor("Proveedor seeder"), "400", "1.500");
		movimiento(lote, TipoMovimiento.ENTRADA, "SALDO_INICIAL", "400", "SALDO_INICIAL",
				HOY.minusDays(30).atStartOfDay());
		MockHttpSession sesion = iniciarSesion(Rol.ALMACENISTA);

		mockMvc.perform(get("/lotes/" + lote.getId() + "/trazabilidad").session(sesion))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("Saldo inicial")))
				.andExpect(content().string(not(containsString("Orden de compra"))));
	}

	@Test
	@DisplayName("AC-M08.10 ◆ el saldo final de la línea de tiempo cuadra con cantidad_actual")
	void saldoFinalCuadraConCantidadActual() throws Exception {
		Insumo insumo = insumo("Harina cuadre");
		Lote lote = lote(insumo, proveedor("Proveedor cuadre"), "1000", "2.000");
		movimiento(lote, TipoMovimiento.ENTRADA, "SALDO_INICIAL", "1000", "SALDO_INICIAL",
				HOY.minusDays(5).atStartOfDay());
		Produccion produccion = produccion(receta("Pan cuadre"), "10", HOY.minusDays(3));
		movimiento(lote, TipoMovimiento.SALIDA, "PRODUCCION", "150", "PRODUCCION:" + produccion.getId(),
				HOY.minusDays(3).atTime(8, 0));
		ConteoFisico conteo = conteo(insumo, "50");
		movimiento(lote, TipoMovimiento.AJUSTE, "CONTEO", "50", "CONTEO:" + conteo.getId(),
				HOY.minusDays(2).atTime(8, 0));
		movimiento(lote, TipoMovimiento.AJUSTE, "RETIRO", "100", "CAUSA:VENCIMIENTO",
				HOY.minusDays(1).atTime(8, 0));
		lote.setCantidadActual(new BigDecimal("800"));
		lotes.save(lote);
		MockHttpSession sesion = iniciarSesion(Rol.ALMACENISTA);

		String html = mockMvc.perform(get("/lotes/" + lote.getId() + "/trazabilidad").session(sesion))
				.andExpect(status().isOk())
				.andReturn().getResponse().getContentAsString();
		assertThat(lote.getCantidadActual()).isEqualByComparingTo("800");
		assertThat(html).contains("Saldo: " + FormatoCantidad.numero(new BigDecimal("1000")) + " g")
				.contains("Saldo: " + FormatoCantidad.numero(new BigDecimal("850")) + " g")
				.contains("Saldo: " + FormatoCantidad.numero(new BigDecimal("900")) + " g")
				.contains("Saldo: " + FormatoCantidad.numero(new BigDecimal("800")) + " g");
	}

	@Test
	@DisplayName("AC-M08.7 ◆ lote inexistente responde 404")
	void loteInexistente() throws Exception {
		mockMvc.perform(get("/lotes/999999999/trazabilidad").session(iniciarSesion(Rol.ADMINISTRADOR)))
				.andExpect(status().isNotFound());
	}

	@Test
	@DisplayName("AC-M08.8 ◆ solo Administrador y Almacenista; el Cajero no ve lotes")
	void accesoPorRol() throws Exception {
		Insumo insumo = insumo("Harina privada");
		Lote lote = lote(insumo, proveedor("Proveedor privado"), "100", "2.000");
		String url = "/lotes/" + lote.getId() + "/trazabilidad";

		for (Rol rol : new Rol[] { Rol.ADMINISTRADOR, Rol.ALMACENISTA }) {
			mockMvc.perform(get(url).session(iniciarSesion(rol))).andExpect(status().isOk());
		}
		for (Rol rol : new Rol[] { Rol.COMPRADOR, Rol.PANADERO, Rol.CAJERO }) {
			MvcResult respuesta = mockMvc.perform(get(url).session(iniciarSesion(rol)))
					.andExpect(status().isForbidden())
					.andReturn();
			assertThat(respuesta.getResponse().getContentAsString()).doesNotContain(lote.getNumeroLote());
		}
		MvcResult cajero = mockMvc.perform(get("/insumos/" + insumo.getId()).session(iniciarSesion(Rol.CAJERO)))
				.andExpect(status().isForbidden())
				.andReturn();
		assertThat(cajero.getResponse().getContentAsString()).doesNotContain("Trazabilidad");
	}

	@Test
	@DisplayName("AC-M08.9 enlaces Trazabilidad desde el detalle del insumo y desde el kardex")
	void enlacesDesdeDetalleYKardex() throws Exception {
		Insumo insumo = insumo("Harina con enlaces");
		Lote lote = lote(insumo, proveedor("Proveedor enlaces"), "200", "2.000");
		movimiento(lote, TipoMovimiento.ENTRADA, "SALDO_INICIAL", "200", "SALDO_INICIAL",
				HOY.minusDays(1).atStartOfDay());
		MockHttpSession sesion = iniciarSesion(Rol.ALMACENISTA);
		String ruta = "/lotes/" + lote.getId() + "/trazabilidad";

		mockMvc.perform(get("/insumos/" + insumo.getId()).session(sesion))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("Trazabilidad")))
				.andExpect(content().string(containsString("href=\"" + ruta + "\"")));
		mockMvc.perform(get("/insumos/" + insumo.getId() + "/kardex").session(sesion))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("Trazabilidad")))
				.andExpect(content().string(containsString("href=\"" + ruta + "\"")));
	}

	@Test
	@DisplayName("AC-M08.10 ◆ Mockito: una sola consulta de movimientos y una sola carga de producciones")
	void consultaAgregadaSinNplusUno() throws Exception {
		Insumo insumo = insumo("Harina sin N+1");
		Lote lote = lote(insumo, proveedor("Proveedor N+1"), "1000", "2.000");
		Produccion p1 = produccion(receta("Pan N+1"), "10", HOY.minusDays(2));
		movimiento(lote, TipoMovimiento.ENTRADA, "SALDO_INICIAL", "1000", "SALDO_INICIAL",
				HOY.minusDays(3).atStartOfDay());
		movimiento(lote, TipoMovimiento.SALIDA, "PRODUCCION", "100", "PRODUCCION:" + p1.getId(),
				HOY.minusDays(2).atTime(9, 0));

		Object controlador = contexto.getBean("trazabilidadLoteController");
		MovimientoInventarioRepository movimientosMock = mock(MovimientoInventarioRepository.class);
		ProduccionRepository produccionesMock = mock(ProduccionRepository.class);
		List<MovimientoInventario> movimientosReales = movimientos.findAll().stream()
				.filter(m -> m.getLote() != null && m.getLote().getId().equals(lote.getId()))
				.collect(Collectors.toList());
		List<Produccion> produccionesReales = producciones.findAllById(Set.of(p1.getId())).stream()
				.collect(Collectors.toList());
		when(movimientosMock.findByInsumoOrderByFechaAscIdAsc(any())).thenReturn(movimientosReales);
		doReturn(produccionesReales).when(produccionesMock).findAllById(anyCollection());

		Object movimientosOriginales = ReflectionTestUtils.getField(controlador, "movimientoRepository");
		Object produccionesOriginales = ReflectionTestUtils.getField(controlador, "produccionRepository");
		try {
			ReflectionTestUtils.setField(controlador, "movimientoRepository", movimientosMock);
			ReflectionTestUtils.setField(controlador, "produccionRepository", produccionesMock);
			mockMvc.perform(get("/lotes/" + lote.getId() + "/trazabilidad")
					.session(iniciarSesion(Rol.ALMACENISTA)))
					.andExpect(status().isOk())
					.andExpect(content().string(containsString("Producción")));
			verify(movimientosMock, times(1)).findByInsumoOrderByFechaAscIdAsc(any());
			verify(produccionesMock, times(1)).findAllById(anyCollection());
		} finally {
			ReflectionTestUtils.setField(controlador, "movimientoRepository", movimientosOriginales);
			ReflectionTestUtils.setField(controlador, "produccionRepository", produccionesOriginales);
		}
	}
}
