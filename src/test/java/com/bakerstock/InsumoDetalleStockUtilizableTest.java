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
import com.bakerstock.dominio.Rol;
import com.bakerstock.dominio.UnidadBase;
import com.bakerstock.dominio.Usuario;
import com.bakerstock.repositorio.InsumoRepository;
import com.bakerstock.repositorio.LoteRepository;
import com.bakerstock.repositorio.UsuarioRepository;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class InsumoDetalleStockUtilizableTest {

	private static final String CLAVE = "ClaveSegura1*";
	private static final LocalDate HOY = LocalDate.now();

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private UsuarioRepository usuarios;

	@Autowired
	private InsumoRepository insumos;

	@Autowired
	private LoteRepository lotes;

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
				.andExpect(redirectedUrl("/"))
				.andReturn();
		return (MockHttpSession) login.getRequest().getSession(false);
	}

	private MockHttpSession iniciarSesion(Rol rol) throws Exception {
		return iniciarSesion(crearUsuario(rol));
	}

	private Insumo crearInsumo(String nombre) {
		Insumo insumo = new Insumo();
		insumo.setNombre(nombre + "-" + UUID.randomUUID());
		insumo.setUnidadBase(UnidadBase.G);
		insumo.setCategoria(Categoria.HARINAS);
		insumo.setStockMinimo(new BigDecimal("1000"));
		insumo.setActivo(true);
		return insumos.save(insumo);
	}

	private Lote crearLote(Insumo insumo, String cantidad, LocalDate vencimiento) {
		Lote lote = new Lote();
		lote.setInsumo(insumo);
		lote.setNumeroLote("L-" + vencimiento);
		lote.setCantidadInicial(new BigDecimal(cantidad));
		lote.setCantidadActual(new BigDecimal(cantidad));
		lote.setCostoUnitario(new BigDecimal("1.500"));
		lote.setFechaRecepcion(vencimiento.minusDays(30));
		lote.setFechaVencimiento(vencimiento);
		return lotes.save(lote);
	}

	@Test
	@DisplayName("AC-026.2 el detalle muestra stock total y stock utilizable, excluyendo lotes vencidos")
	void stockUtilizableExcluyeVencidos() throws Exception {
		Insumo insumo = crearInsumo("Harina");
		crearLote(insumo, "500", HOY.minusDays(1));
		crearLote(insumo, "1000", HOY.plusDays(30));
		MockHttpSession sesion = iniciarSesion(crearUsuario(Rol.ALMACENISTA));

		mockMvc.perform(get("/insumos/{id}", insumo.getId()).session(sesion))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("1500")))
				.andExpect(content().string(containsString("1000")));
	}

	@Test
	@DisplayName("El aviso de lotes vencidos con stock se muestra solo a Administrador y Almacenista")
	void avisoLotesVencidos() throws Exception {
		Insumo insumo = crearInsumo("Harina");
		crearLote(insumo, "20000", HOY.minusDays(10));
		crearLote(insumo, "25000", HOY.plusDays(90));

		for (Rol rol : new Rol[] { Rol.ADMINISTRADOR, Rol.ALMACENISTA }) {
			MockHttpSession sesion = iniciarSesion(rol);
			mockMvc.perform(get("/insumos/{id}", insumo.getId()).session(sesion))
					.andExpect(status().isOk())
					.andExpect(content().string(containsString("20000 g en lotes vencidos pendientes de retiro")))
					.andExpect(content().string(containsString("Ver lotes vencidos")));
		}

		for (Rol rol : new Rol[] { Rol.COMPRADOR, Rol.PANADERO }) {
			MockHttpSession sesion = iniciarSesion(rol);
			mockMvc.perform(get("/insumos/{id}", insumo.getId()).session(sesion))
					.andExpect(status().isOk())
					.andExpect(content().string(not(containsString("en lotes vencidos pendientes de retiro"))));
		}
	}
}