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
import com.bakerstock.dominio.ConteoFisico;
import com.bakerstock.dominio.Insumo;
import com.bakerstock.dominio.Lote;
import com.bakerstock.dominio.Rol;
import com.bakerstock.dominio.UnidadBase;
import com.bakerstock.dominio.Usuario;
import com.bakerstock.repositorio.ConteoFisicoRepository;
import com.bakerstock.repositorio.InsumoRepository;
import com.bakerstock.repositorio.LoteRepository;
import com.bakerstock.repositorio.UsuarioRepository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ConteoFisicoDetalleTest {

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
	private ConteoFisicoRepository conteos;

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
		insumo.setStockMinimo(new BigDecimal("100"));
		insumo.setActivo(true);
		return insumos.save(insumo);
	}

	private Lote lote(Insumo insumo, String cantidad) {
		Lote lote = new Lote();
		lote.setInsumo(insumo);
		lote.setNumeroLote("L-" + UUID.randomUUID());
		lote.setCantidadInicial(new BigDecimal(cantidad));
		lote.setCantidadActual(new BigDecimal(cantidad));
		lote.setCostoUnitario(new BigDecimal("2.00"));
		lote.setFechaRecepcion(LocalDate.now());
		lote.setFechaVencimiento(LocalDate.now().plusDays(10));
		return lotes.save(lote);
	}

	private Long registrarConteo(MockHttpSession sesion, Insumo insumo, String cantidad, String causa) throws Exception {
		mockMvc.perform(post("/inventario/conteos/nuevo").session(sesion).with(csrf())
						.param("insumoId", insumo.getId().toString())
						.param("cantidadContada", cantidad)
						.param("causa", causa))
				.andExpect(status().is3xxRedirection());
		return conteos.findAll().stream()
				.filter(c -> c.getInsumo().getId().equals(insumo.getId()))
				.reduce((a, b) -> b).orElseThrow().getId();
	}

	@Test
	@DisplayName("REQ-BAK-M14 detalle de conteo con faltante muestra diferencia con signo, chip y ajuste")
	void detalleFaltante() throws Exception {
		Insumo insumo = insumo("Harina");
		Lote lote = lote(insumo, "1000");
		MockHttpSession sesion = iniciarSesion(Rol.ALMACENISTA);
		Long id = registrarConteo(sesion, insumo, "850", "MERMA");

		mockMvc.perform(get("/inventario/conteos/" + id).session(sesion))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString(insumo.getNombre())))
				.andExpect(content().string(containsString("-150")))
				.andExpect(content().string(containsString("Faltante")))
				.andExpect(content().string(containsString("MERMA")))
				.andExpect(content().string(containsString(lote.getNumeroLote())))
				.andExpect(content().string(containsString("Ajuste")));
	}

	@Test
	@DisplayName("REQ-BAK-M14 detalle de conteo con sobrante muestra signo positivo y chip ámbar")
	void detalleSobrante() throws Exception {
		Insumo insumo = insumo("Azúcar");
		Lote lote = lote(insumo, "1000");
		MockHttpSession sesion = iniciarSesion(Rol.ALMACENISTA);
		Long id = registrarConteo(sesion, insumo, "1200", "ERROR_DE_CONTEO");

		mockMvc.perform(get("/inventario/conteos/" + id).session(sesion))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("+200")))
				.andExpect(content().string(containsString("Sobrante")))
				.andExpect(content().string(containsString(lote.getNumeroLote())));
	}

	@Test
	@DisplayName("REQ-BAK-M14 detalle sin diferencia no muestra causa ni movimientos")
	void detalleSinDiferencia() throws Exception {
		Insumo insumo = insumo("Sal");
		lote(insumo, "1000");
		MockHttpSession sesion = iniciarSesion(Rol.ALMACENISTA);
		Long id = registrarConteo(sesion, insumo, "1000", "");

		mockMvc.perform(get("/inventario/conteos/" + id).session(sesion))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("Sin diferencia")))
				.andExpect(content().string(not(containsString("MERMA"))))
				.andExpect(content().string(containsString("No hay movimientos de ajuste")));
	}

	@Test
	@DisplayName("REQ-BAK-M14 detalle inexistente responde 404")
	void detalleInexistente() throws Exception {
		MockHttpSession sesion = iniciarSesion(Rol.ALMACENISTA);
		mockMvc.perform(get("/inventario/conteos/999999").session(sesion))
				.andExpect(status().isNotFound());
	}

	@Test
	@DisplayName("REQ-BAK-M14 listado con filtros por insumo, fechas y tipo de diferencia")
	void filtros() throws Exception {
		Insumo insumoFaltante = insumo("HarinaFiltro");
		Insumo insumoSobrante = insumo("AzucarFiltro");
		lote(insumoFaltante, "1000");
		lote(insumoSobrante, "1000");
		MockHttpSession sesion = iniciarSesion(Rol.ALMACENISTA);
		registrarConteo(sesion, insumoFaltante, "900", "MERMA");
		registrarConteo(sesion, insumoSobrante, "1100", "OTRA");

		mockMvc.perform(get("/inventario/conteos")
						.param("insumoId", insumoFaltante.getId().toString())
						.param("tipo", "FALTANTE")
						.param("desde", LocalDate.now().minusDays(1).toString())
						.param("hasta", LocalDate.now().plusDays(1).toString())
						.session(sesion))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString(insumoFaltante.getNombre())))
				.andExpect(content().string(containsString("chip--rojo")))
				.andExpect(content().string(not(containsString("chip--ambar"))))
				.andExpect(content().string(containsString("Ver detalle")));
	}

	@Test
	@DisplayName("REQ-BAK-M14 formulario avisa que los vencidos se retiran en Lotes vencidos y no ofrece VENCIMIENTO")
	void avisoVencidos() throws Exception {
		MockHttpSession sesion = iniciarSesion(Rol.ALMACENISTA);
		mockMvc.perform(get("/inventario/conteos/nuevo").session(sesion))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("Los lotes vencidos se retiran en Lotes vencidos")))
				.andExpect(content().string(containsString("/lotes/vencidos")))
				.andExpect(content().string(not(containsString("value=\"VENCIMIENTO\""))))
				.andExpect(content().string(containsString("Contado menos stock del sistema")));
	}

	@Test
	@DisplayName("REQ-BAK-M14 conteo histórico con causa VENCIMIENTO sigue visible")
	void historicoVencimientoVisible() throws Exception {
		Insumo insumo = insumo("HistoricoVencido");
		String correo = crearUsuario(Rol.ALMACENISTA);
		MockHttpSession sesion = iniciarSesion(correo);
		ConteoFisico conteo = new ConteoFisico();
		conteo.setInsumo(insumo);
		conteo.setCantidadSistema(new BigDecimal("100"));
		conteo.setCantidadContada(new BigDecimal("90"));
		conteo.setDiferencia(new BigDecimal("-10"));
		conteo.setCausa("VENCIMIENTO");
		conteo.setFecha(LocalDate.now());
		conteo.setUsuario(usuarios.findByCorreoIgnoreCase(correo).orElseThrow());
		conteos.save(conteo);

		mockMvc.perform(get("/inventario/conteos").session(sesion))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString(insumo.getNombre())))
				.andExpect(content().string(containsString("VENCIMIENTO")));
	}

	@Test
	@DisplayName("REQ-BAK-M14 POST con causa VENCIMIENTO se rechaza con mensaje específico")
	void postVencimientoRechazado() throws Exception {
		Insumo insumo = insumo("VencidoRechazado");
		lote(insumo, "1000");
		MockHttpSession sesion = iniciarSesion(Rol.ALMACENISTA);
		long antes = conteos.count();

		mockMvc.perform(post("/inventario/conteos/nuevo").session(sesion).with(csrf())
						.param("insumoId", insumo.getId().toString())
						.param("cantidadContada", "900")
						.param("causa", "VENCIMIENTO"))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("Los lotes vencidos se retiran en Lotes vencidos")));

		assertThat(conteos.count()).isEqualTo(antes);
	}

	@Test
	@DisplayName("REQ-BAK-M14 acceso por rol: Almacenista y Administrador ven el detalle; los demás 403")
	void accesoPorRol() throws Exception {
		Insumo insumo = insumo("AccesoDetalle");
		lote(insumo, "1000");
		MockHttpSession sesionAlmacenista = iniciarSesion(Rol.ALMACENISTA);
		Long id = registrarConteo(sesionAlmacenista, insumo, "1000", "");

		MockHttpSession sesionAdmin = iniciarSesion(Rol.ADMINISTRADOR);
		mockMvc.perform(get("/inventario/conteos/" + id).session(sesionAdmin))
				.andExpect(status().isOk());
		for (Rol rol : new Rol[] { Rol.COMPRADOR, Rol.PANADERO, Rol.CAJERO }) {
			MockHttpSession sesion = iniciarSesion(rol);
			mockMvc.perform(get("/inventario/conteos/" + id).session(sesion))
					.andExpect(status().isForbidden());
		}
	}
}
