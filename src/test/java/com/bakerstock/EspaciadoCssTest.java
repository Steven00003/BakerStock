package com.bakerstock;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class EspaciadoCssTest {

	private static final Path CSS = Path.of("src/main/resources/static/css/bakerstock.css");
	private static final Pattern ESPACIADO_FIJO = Pattern.compile(
			"(?m)^[\\t ]*(margin|padding|gap|row-gap|column-gap|border-spacing)[-\\w]*:\\s*"
					+ "(?!\\s*(?:0\\b|auto\\b|inherit\\b|initial\\b|revert\\b|var\\(--espacio-))[^;]+;");

	private String css() throws Exception {
		return Files.readString(CSS);
	}

	private String bloque(String selector) throws Exception {
		String contenido = css();
		Matcher matcher = Pattern.compile("(?m)^[\\t ]*" + Pattern.quote(selector) + "\\s*\\{").matcher(contenido);
		assertThat(matcher.find()).as("regla %s", selector).isTrue();
		int profundidad = 1;
		int fin = matcher.end();
		while (profundidad > 0 && fin < contenido.length()) {
			char c = contenido.charAt(fin++);
			if (c == '{') {
				profundidad++;
			} else if (c == '}') {
				profundidad--;
			}
		}
		return contenido.substring(matcher.end(), fin - 1);
	}

	@Test
	@DisplayName("REQ-BAK-M15 la escala de espaciado define --espacio-1 a --espacio-6")
	void escalaDefinida() throws Exception {
		String css = css();
		assertThat(css).contains("--espacio-1: .25rem", "--espacio-2: .5rem", "--espacio-3: .75rem",
				"--espacio-4: 1rem", "--espacio-5: 1.5rem", "--espacio-6: 2.25rem");
	}

	@Test
	@DisplayName("REQ-BAK-M15 campos usan --espacio-4 y etiqueta→campo usa --espacio-1")
	void espaciadoFormularios() throws Exception {
		assertThat(bloque(".form-control,\n.form-select")).contains("padding: var(--espacio-4)");
		assertThat(bloque(".form-label")).contains("margin-bottom: var(--espacio-1)");
		assertThat(bloque(".formulario")).contains("gap: var(--espacio-5)");
		assertThat(bloque(".botones-formulario")).contains("gap: var(--espacio-3)");
	}

	@Test
	@DisplayName("REQ-BAK-M15 título→contenido usa --espacio-5 y secciones usan --espacio-6")
	void espaciadoTitulosYSecciones() throws Exception {
		assertThat(bloque(".cabecera-pagina")).contains("margin-bottom: var(--espacio-5)");
		assertThat(bloque(".panel")).contains("margin-bottom: var(--espacio-6)");
		assertThat(bloque(".panel-tabla")).contains("margin-bottom: var(--espacio-6)");
		assertThat(bloque(".titulo-pagina")).contains("margin-bottom: var(--espacio-1)");
	}

	@Test
	@DisplayName("REQ-BAK-M15 botones, tablas y filtros usan variables de espaciado")
	void espaciadoComponentes() throws Exception {
		assertThat(bloque(".btn")).contains("padding: var(--espacio-3) var(--espacio-4)");
		assertThat(bloque(".btn-sm")).contains("padding: var(--espacio-1) var(--espacio-3)");
		assertThat(bloque(".btn-lg")).contains("padding: var(--espacio-4) var(--espacio-5)");
		assertThat(bloque(".tabla-suave tbody td")).contains("padding: var(--espacio-4)");
		assertThat(bloque(".buscador")).contains("gap: var(--espacio-3)", "padding: var(--espacio-4)");
	}

	@Test
	@DisplayName("REQ-BAK-M15 no quedan espaciados fijos en formularios, tarjetas, tablas, títulos, filtros ni botones")
	void sinEspaciadoFijoEnComponentes() throws Exception {
		String css = css();
		for (String selector : new String[] {
				".formulario-panel", ".formulario", ".form-label", ".form-control,\n.form-select",
				".campo__ayuda", ".mensaje-validacion", ".botones-formulario",
				".tarjeta-cristal", ".tarjeta-stock", ".panel", ".panel__cabecera",
				".panel__cuerpo", ".panel-tabla", ".tabla-suave", ".tabla-suave caption",
				".tabla-suave thead th", ".tabla-suave tbody td", ".btn", ".btn-sm", ".btn-lg",
				".btn-accion", ".buscador", ".auth-panel", ".auth-cabecera", ".cabecera-pagina",
				".titulo-pagina", ".titulo-seccion" }) {
			assertThat(ESPACIADO_FIJO.matcher(bloque(selector)).find()).as("espaciado fijo en %s", selector).isFalse();
		}
	}

	@Test
	@DisplayName("REQ-BAK-M15 filas dinámicas, móvil y modo oscuro no reintroducen espaciado fijo")
	void sinEspaciadoFijoEnContextos() throws Exception {
		String css = css();
		assertThat(css).contains("--espacio-1", "--espacio-6");
		assertThat(ESPACIADO_FIJO.matcher(bloque(".tabla-apilada tbody tr")).find()).isFalse();
		assertThat(ESPACIADO_FIJO.matcher(bloque("@media (max-width: 767.98px)")).find()).isFalse();
		assertThat(ESPACIADO_FIJO.matcher(bloque("[data-tema=\"horno\"]")).find()).isFalse();
	}
}
