package com.bakerstock.web;

import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

import com.bakerstock.dominio.Lote;
import com.bakerstock.repositorio.LoteRepository;

@Controller
public class CalendarioVencimientosController {

	private static final List<String> DIAS_SEMANA = List.of(
			"Lunes", "Martes", "Miércoles", "Jueves", "Viernes", "Sábado", "Domingo");

	private final Clock clock;
	private final LoteRepository loteRepository;

	public CalendarioVencimientosController(Clock clock, LoteRepository loteRepository) {
		this.clock = clock;
		this.loteRepository = loteRepository;
	}

	@GetMapping("/lotes/calendario")
	public String calendario(@RequestParam(required = false) String mes,
			@RequestParam(required = false) String dia,
			Authentication authentication,
			Model model) {
		LocalDate hoy = LocalDate.now(clock);
		YearMonth consultado = CalendarioVencimientos.mes(mes, hoy);
		Map<LocalDate, Long> conteos = CalendarioVencimientos.conteos(loteRepository, consultado);
		LocalDate seleccionado = CalendarioVencimientos.diaSeleccionado(dia, consultado, hoy, conteos);

		model.addAttribute("mes", consultado);
		model.addAttribute("mesTexto", CalendarioVencimientos.textoMes(consultado));
		model.addAttribute("mesParametro", consultado.toString());
		model.addAttribute("mesAnterior", consultado.minusMonths(1).toString());
		model.addAttribute("mesSiguiente", consultado.plusMonths(1).toString());
		model.addAttribute("semanas", CalendarioVencimientos.semanas(consultado, hoy, conteos));
		model.addAttribute("resumen", CalendarioVencimientos.resumen(conteos, hoy));
		model.addAttribute("hoy", hoy);
		model.addAttribute("diaSeleccionado", seleccionado);
		model.addAttribute("etiquetaDia", CalendarioVencimientos.etiquetaDia(seleccionado));
		model.addAttribute("lotesDia", loteRepository.findVigentesPorFecha(seleccionado));
		model.addAttribute("semanaDias", DIAS_SEMANA);
		model.addAttribute("puedeVerTrazabilidad", puedeVerTrazabilidad(authentication));
		return "lotes/calendario";
	}

	private boolean puedeVerTrazabilidad(Authentication authentication) {
		if (authentication == null) {
			return false;
		}
		return authentication.getAuthorities().stream()
				.map(GrantedAuthority::getAuthority)
				.anyMatch(autoridad -> autoridad.equals("ROLE_ADMINISTRADOR")
						|| autoridad.equals("ROLE_ALMACENISTA"));
	}
}
