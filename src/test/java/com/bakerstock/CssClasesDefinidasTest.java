package com.bakerstock;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class CssClasesDefinidasTest {

	private static final Set<String> EXCEPCIONES = Set.of(
			"and", "bi", "bi-arrow-clockwise", "bi-arrow-down", "bi-arrow-down-circle",
			"bi-arrow-down-right", "bi-arrow-left", "bi-arrow-right", "bi-basket2", "bi-bell",
			"bi-box", "bi-box-arrow-in-right", "bi-box-seam", "bi-boxes", "bi-brightness-high",
			"bi-calendar3", "bi-cart-plus", "bi-cart3", "bi-cash-coin", "bi-cash-stack",
			"bi-check-circle", "bi-check2-circle", "bi-chevron-down", "bi-chevron-left",
			"bi-chevron-right", "bi-clipboard-check", "bi-clipboard-plus", "bi-clipboard2-check",
			"bi-clock-history", "bi-currency-dollar", "bi-diagram-3", "bi-door-open",
			"bi-download", "bi-envelope-paper", "bi-exclamation-octagon", "bi-exclamation-octagon-fill",
			"bi-eye", "bi-eye-slash", "bi-fire", "bi-funnel", "bi-gear", "bi-hash",
			"bi-hourglass-split", "bi-house-door", "bi-info-circle-fill", "bi-journal-bookmark",
			"bi-journal-text", "bi-key", "bi-list", "bi-moon-stars", "bi-oven", "bi-pause-circle",
			"bi-pencil", "bi-people", "bi-person-badge", "bi-person-check", "bi-person-circle",
			"bi-person-dash", "bi-person-plus", "bi-play-circle", "bi-plus-lg", "bi-printer",
			"bi-receipt", "bi-receipt-cutoff", "bi-rulers", "bi-search", "bi-send",
			"bi-shield-check", "bi-shield-lock", "bi-speedometer2", "bi-stars", "bi-sun",
			"bi-tag", "bi-trash", "bi-truck", "bi-x-circle", "bi-x-lg", "bi-x-octagon",
			"col-sm-3", "col-sm-9", "d-inline", "form-control-sm", "m-0", "mb-0", "ms-auto",
			"mt-3", "null", "page-item", "page-link", "pagination", "row", "sr-only",
			"text-bg-danger", "text-bg-warning", "text-end", "vapor-grupo", "w-100", "w-auto");

	@Test
	@DisplayName("Todas las clases propias usadas en plantillas tienen regla en bakerstock.css")
	void clasesDefinidas() throws Exception {
		String css = Files.readString(Path.of("src/main/resources/static/css/bakerstock.css"));
		Set<String> definidas = new HashSet<>();
		Matcher cssMatcher = Pattern.compile("\\.([A-Za-z_][A-Za-z0-9_-]*)").matcher(css);
		while (cssMatcher.find()) {
			definidas.add(cssMatcher.group(1));
		}

		Set<String> usadas = new HashSet<>();
		Path templates = Path.of("src/main/resources/templates");
		Files.walk(templates).filter(p -> p.toString().endsWith(".html")).forEach(p -> {
			try {
				String html = Files.readString(p);
				Matcher m = Pattern.compile("class(?:append)?\\s*=\\s*\"([^\"]*)\"").matcher(html);
				while (m.find()) {
					for (String token : m.group(1).split("\\s+")) {
						if (token.matches("[A-Za-z_][A-Za-z0-9_-]*")) {
							usadas.add(token);
						}
					}
				}
			} catch (Exception e) {
				throw new RuntimeException(e);
			}
		});

		List<String> faltantes = new ArrayList<>();
		for (String clase : usadas) {
			if (EXCEPCIONES.contains(clase)) {
				continue;
			}
			if (!definidas.contains(clase)) {
				faltantes.add(clase);
			}
		}
		assertThat(faltantes).as("Clases propias sin regla CSS").isEmpty();
	}
}
