package com.bakerstock;

import java.util.List;
import java.util.Locale;
import java.util.UUID;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.MessageSource;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import com.bakerstock.dominio.Categoria;
import com.bakerstock.dominio.Insumo;
import com.bakerstock.dominio.Rol;
import com.bakerstock.dominio.UnidadBase;
import com.bakerstock.dominio.Usuario;
import com.bakerstock.repositorio.InsumoRepository;
import com.bakerstock.repositorio.UsuarioRepository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class MensajesErrorTest {

	private static final String CLAVE = "ClaveSegura1*";
	private static final List<String> CODIGOS = List.of(
			"DATO_INVALIDO", "DATO_DUPLICADO", "STOCK_INSUFICIENTE", "LOTE_VENCIDO", "ACCESO_DENEGADO");

	@Autowired
	private MessageSource mensajes;
	@Autowired
	private MockMvc mockMvc;
	@Autowired
	private UsuarioRepository usuarios;
	@Autowired
	private InsumoRepository insumos;
	@Autowired
	private PasswordEncoder encoder;

	private record Caso(String clave, Object[] argumentos, String campo, String correccion) {
	}

	private List<Caso> casos() {
		return List.of(
				new Caso("validacion.insumo.nombre.obligatorio", new Object[0], "nombre del insumo", "Escribe un nombre"),
				new Caso("validacion.insumo.nombre.duplicado", new Object[] { "Harina" }, "nombre", "Usa otro nombre"),
				new Caso("validacion.insumo.unidad.invalida", new Object[] { "KG" }, "unidad base", "Selecciona"),
				new Caso("validacion.insumo.categoria.obligatoria", new Object[0], "categoría", "Selecciona"),
				new Caso("validacion.insumo.stock.negativo", new Object[] { "-1" }, "stock mínimo", "Escribe 0"),
				new Caso("validacion.proveedor.nit.duplicado", new Object[] { "900001-1" }, "NIT", "Revisa el NIT"),
				new Caso("validacion.usuario.correo.duplicado", new Object[] { "ya@bakerstock.test" }, "correo", "Usa otro correo"),
				new Caso("validacion.contrasena.nueva.formato", new Object[0], "contraseña", "Escribe una contraseña"),
				new Caso("validacion.produccion.receta.obligatoria", new Object[0], "receta", "Selecciona una receta"),
				new Caso("validacion.produccion.cantidad.positiva", new Object[0], "cantidad obtenida", "Escribe una cantidad"),
				new Caso("validacion.conteo.causa.obligatoria", new Object[] { "2", "g" }, "causa", "Selecciona una causa"),
				new Caso("validacion.orden.motivo.rechazo", new Object[0], "motivo", "escribe el motivo"),
				new Caso("validacion.orden.no.autorizada", new Object[0], "orden", "Espera la decisión"),
				new Caso("validacion.recepcion.vencimiento.pasado", new Object[] { "L-1", "2026-01-01", "2026-11-28" },
						"vencimiento", "Elige una fecha"),
				new Caso("validacion.venta.stock", new Object[] { "Pan", "5", "2", "3" }, "cantidad", "Ajusta la cantidad"),
				new Caso("validacion.precio.entero", new Object[0], "precio", "Escribe el precio"),
				new Caso("validacion.lote.retiro", new Object[0], "lote", "Vuelve a la lista"),
				new Caso("error.403.texto", new Object[0], "permiso", "quedó registrado"));
	}

	@Test
	@DisplayName("REQ-BAK-M15 18 mensajes nombran el campo y la corrección, sin códigos internos")
	void mensajesComprensibles() {
		for (Caso caso : casos()) {
			String texto = mensajes.getMessage(caso.clave(), caso.argumentos(), Locale.forLanguageTag("es"));
			assertThat(texto).as(caso.clave()).contains(caso.campo()).contains(caso.correccion());
			for (String codigo : CODIGOS) {
				assertThat(texto).as(caso.clave()).doesNotContain(codigo);
			}
		}
	}

	@Test
	@DisplayName("REQ-BAK-M15 un formulario rechazado no muestra códigos internos al usuario")
	void formularioSinCodigos() throws Exception {
		Usuario usuario = new Usuario();
		usuario.setNombre("Administrador");
		usuario.setCorreo("admin-mensajes-" + UUID.randomUUID() + "@bakerstock.test");
		usuario.setContrasenaHash(encoder.encode(CLAVE));
		usuario.setRol(Rol.ADMINISTRADOR);
		usuario.setActivo(true);
		usuario = usuarios.save(usuario);
		MvcResult login = mockMvc.perform(formLogin().user(usuario.getCorreo()).password(CLAVE))
				.andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl("/"))
				.andReturn();
		MockHttpSession sesion = (MockHttpSession) login.getRequest().getSession(false);

		Insumo existente = new Insumo();
		existente.setNombre("Insumo repetido " + UUID.randomUUID());
		existente.setUnidadBase(UnidadBase.G);
		existente.setCategoria(Categoria.HARINAS);
		existente.setStockMinimo(java.math.BigDecimal.ZERO);
		existente.setActivo(true);
		existente = insumos.save(existente);

		MvcResult respuesta = mockMvc.perform(post("/insumos/nuevo").session(sesion).with(csrf())
						.param("nombre", existente.getNombre())
						.param("unidadBase", "G")
						.param("categoria", "HARINAS")
						.param("stockMinimo", "0"))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("Ya existe un insumo")))
				.andExpect(content().string(containsString("Usa otro nombre")))
				.andExpect(content().string(not(containsString("DATO_DUPLICADO"))))
				.andReturn();

		for (String codigo : CODIGOS) {
			assertThat(respuesta.getResponse().getContentAsString()).doesNotContain(codigo);
		}
	}
}
