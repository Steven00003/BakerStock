package com.bakerstock.web;

import java.util.List;

import org.springframework.data.domain.PageRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

import com.bakerstock.repositorio.InsumoRepository;

@Controller
public class BusquedaRapidaController {

	private static final int MINIMO_CARACTERES = 2;
	private static final int MAXIMO_RESULTADOS = 8;

	private final InsumoRepository insumos;

	public BusquedaRapidaController(InsumoRepository insumos) {
		this.insumos = insumos;
	}

	@GetMapping("/buscar")
	public ResponseEntity<List<ResultadoBusqueda>> buscar(
			@RequestParam(name = "q", required = false) String q,
			Authentication autenticacion) {
		if (esCajero(autenticacion)) {
			throw new AccessDeniedException("El Cajero solo puede buscar pantallas");
		}

		String texto = q == null ? "" : q.trim();
		if (texto.length() < MINIMO_CARACTERES) {
			return ResponseEntity.ok(List.of());
		}

		List<ResultadoBusqueda> resultados = insumos
				.buscarRapido(texto, PageRequest.of(0, MAXIMO_RESULTADOS))
				.stream()
				.map(insumo -> new ResultadoBusqueda(insumo.getId(), insumo.getNombre(),
						"/insumos/" + insumo.getId()))
				.toList();
		return ResponseEntity.ok(resultados);
	}

	private boolean esCajero(Authentication autenticacion) {
		return autenticacion != null && autenticacion.getAuthorities().stream()
				.anyMatch(autoridad -> "ROLE_CAJERO".equals(autoridad.getAuthority()));
	}
}
