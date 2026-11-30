package com.bakerstock;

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

import com.bakerstock.dominio.Rol;
import com.bakerstock.dominio.Usuario;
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
class MenuLateralTest {

	private static final String CLAVE = "ClaveSegura1*";

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private UsuarioRepository usuarios;

	@Autowired
	private PasswordEncoder encoder;

	private String crearUsuarioActivo(Rol rol) {
		Usuario usuario = new Usuario();
		usuario.setNombre(rol.name());
		usuario.setCorreo(rol.name().toLowerCase() + "-" + UUID.randomUUID() + "@bakerstock.test");
		usuario.setContrasenaHash(encoder.encode(CLAVE));
		usuario.setRol(rol);
		usuario.setActivo(true);
		usuario.setDebeCambiarContrasena(false);
		return usuarios.save(usuario).getCorreo();
	}

	private MockHttpSession iniciarSesion(Rol rol) throws Exception {
		String correo = crearUsuarioActivo(rol);
		MvcResult login = mockMvc.perform(formLogin().user(correo).password(CLAVE))
				.andExpect(redirectedUrl("/"))
				.andReturn();
		return (MockHttpSession) login.getRequest().getSession(false);
	}

	@Test
	@DisplayName("MEJ-05 el menú lateral del Administrador contiene solo sus opciones")
	void menuAdministrador() throws Exception {
		MockHttpSession sesion = iniciarSesion(Rol.ADMINISTRADOR);
		mockMvc.perform(get("/").session(sesion))
				.andExpect(status().isOk())
				.andExpect(content().string(not(containsString("menu-enlace--directo"))))
				.andExpect(content().string(containsString("Usuarios")))
				.andExpect(content().string(containsString("Auditoría")))
				.andExpect(content().string(containsString("Proveedores")))
				.andExpect(content().string(containsString("Insumos")))
				.andExpect(content().string(containsString("Productos")))
				.andExpect(content().string(containsString("Ventas")))
				.andExpect(content().string(containsString("Ventas pendientes")))
				.andExpect(content().string(containsString("Lotes vencidos")))
				.andExpect(content().string(containsString("Inventario valorizado")))
				.andExpect(content().string(containsString("Recetas")))
				.andExpect(content().string(containsString("Producciones")))
				.andExpect(content().string(containsString("Calendario")))
				.andExpect(content().string(containsString("Alertas")))
				.andExpect(content().string(containsString("Mi perfil")));
	}

	@Test
	@DisplayName("MEJ-05 el menú lateral del Comprador contiene solo sus opciones")
	void menuComprador() throws Exception {
		MockHttpSession sesion = iniciarSesion(Rol.COMPRADOR);
		mockMvc.perform(get("/").session(sesion))
				.andExpect(status().isOk())
				.andExpect(content().string(not(containsString("menu-enlace--directo"))))
				.andExpect(content().string(containsString("data-seccion=\"inventario\"")))
				.andExpect(content().string(containsString("Proveedores")))
				.andExpect(content().string(containsString("Insumos")))
				.andExpect(content().string(containsString("Calendario")))
				.andExpect(content().string(containsString("Órdenes de compra")))
				.andExpect(content().string(containsString("Alertas")))
				.andExpect(content().string(containsString("Mi perfil")))
				.andExpect(content().string(not(containsString("Usuarios"))))
				.andExpect(content().string(not(containsString("Auditoría"))))
				.andExpect(content().string(not(containsString("Productos"))))
				.andExpect(content().string(not(containsString("Ventas"))))
				.andExpect(content().string(not(containsString("Recetas"))))
				.andExpect(content().string(not(containsString("Producciones"))));
	}

	@Test
	@DisplayName("MEJ-05 el menú lateral del Almacenista contiene solo sus opciones")
	void menuAlmacenista() throws Exception {
		MockHttpSession sesion = iniciarSesion(Rol.ALMACENISTA);
		mockMvc.perform(get("/").session(sesion))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("menu-enlace--directo")))
				.andExpect(content().string(containsString("Insumos")))
				.andExpect(content().string(containsString("Lotes vencidos")))
				.andExpect(content().string(containsString("Conteos")))
				.andExpect(content().string(containsString("Inventario valorizado")))
				.andExpect(content().string(containsString("Calendario")))
				.andExpect(content().string(containsString("Alertas")))
				.andExpect(content().string(containsString("Mi perfil")))
				.andExpect(content().string(not(containsString("Usuarios"))))
				.andExpect(content().string(not(containsString("Proveedores"))))
				.andExpect(content().string(not(containsString("Órdenes de compra"))))
				.andExpect(content().string(not(containsString("Productos"))))
				.andExpect(content().string(not(containsString("Ventas"))))
				.andExpect(content().string(not(containsString("Recetas"))))
				.andExpect(content().string(not(containsString("Producciones"))));
	}

	@Test
	@DisplayName("MEJ-05 el menú lateral del Panadero contiene solo sus opciones")
	void menuPanadero() throws Exception {
		MockHttpSession sesion = iniciarSesion(Rol.PANADERO);
		mockMvc.perform(get("/").session(sesion))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("menu-enlace--directo")))
				.andExpect(content().string(containsString("Insumos")))
				.andExpect(content().string(containsString("Recetas")))
				.andExpect(content().string(containsString("Producciones")))
				.andExpect(content().string(containsString("Productos")))
				.andExpect(content().string(containsString("Alertas")))
				.andExpect(content().string(containsString("Mi perfil")))
				.andExpect(content().string(not(containsString("Usuarios"))))
				.andExpect(content().string(not(containsString("Proveedores"))))
				.andExpect(content().string(not(containsString("Órdenes de compra"))))
				.andExpect(content().string(not(containsString("Lotes vencidos"))))
				.andExpect(content().string(not(containsString("Conteos"))))
				.andExpect(content().string(not(containsString("Inventario valorizado"))))
				.andExpect(content().string(not(containsString("Calendario"))));
	}

	@Test
	@DisplayName("MEJ-05 el menú lateral del Cajero no muestra insumos, lotes ni costos")
	void menuCajero() throws Exception {
		MockHttpSession sesion = iniciarSesion(Rol.CAJERO);
		mockMvc.perform(get("/").session(sesion))
				.andExpect(status().isOk())
				.andExpect(content().string(not(containsString("menu-enlace--directo"))))
				.andExpect(content().string(containsString("Productos")))
				.andExpect(content().string(containsString("Ventas")))
				.andExpect(content().string(containsString("Alertas")))
				.andExpect(content().string(containsString("Mi perfil")))
				.andExpect(content().string(not(containsString("Insumos"))))
				.andExpect(content().string(not(containsString("Lotes vencidos"))))
				.andExpect(content().string(not(containsString("Conteos"))))
				.andExpect(content().string(not(containsString("Inventario valorizado"))))
				.andExpect(content().string(not(containsString("Proveedores"))))
				.andExpect(content().string(not(containsString("Órdenes de compra"))))
				.andExpect(content().string(not(containsString("Recetas"))))
				.andExpect(content().string(not(containsString("Producciones"))))
				.andExpect(content().string(not(containsString("Usuarios"))))
				.andExpect(content().string(not(containsString("Auditoría"))))
				.andExpect(content().string(not(containsString("Costo"))))
				.andExpect(content().string(not(containsString("Calendario"))));
	}

	@Test
	@DisplayName("MEJ-05 la opción activa tiene aria-current en el servidor")
	void opcionActiva() throws Exception {
		MockHttpSession sesion = iniciarSesion(Rol.ADMINISTRADOR);
		mockMvc.perform(get("/insumos").session(sesion))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("aria-current=\"page\"")));
	}
}