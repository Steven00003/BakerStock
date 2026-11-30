package com.bakerstock.web;

import java.time.LocalDate;

import java.time.Clock;
import java.time.LocalDate;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

import jakarta.servlet.http.HttpServletRequest;

import com.bakerstock.dominio.EstadoVenta;
import com.bakerstock.repositorio.InsumoRepository;
import com.bakerstock.repositorio.LoteRepository;
import com.bakerstock.repositorio.OrdenCompraRepository;
import com.bakerstock.repositorio.ProductoRepository;
import com.bakerstock.repositorio.VentaRepository;

@ControllerAdvice
public class AlertaModelAdvice {

	private final Clock clock;
	private final InsumoRepository insumoRepository;
	private final LoteRepository loteRepository;
	private final ProductoRepository productoRepository;
	private final VentaRepository ventaRepository;
	private final OrdenCompraRepository ordenCompraRepository;

	@Value("${bakerstock.alertas.stock-bajo-producto:5}")
	private int umbralStockBajoProducto;

	public AlertaModelAdvice(Clock clock, InsumoRepository insumoRepository, LoteRepository loteRepository,
			ProductoRepository productoRepository, VentaRepository ventaRepository,
			OrdenCompraRepository ordenCompraRepository) {
		this.clock = clock;
		this.insumoRepository = insumoRepository;
		this.loteRepository = loteRepository;
		this.productoRepository = productoRepository;
		this.ventaRepository = ventaRepository;
		this.ordenCompraRepository = ordenCompraRepository;
	}

	@ModelAttribute
	public void agregarContadorAlertas(org.springframework.ui.Model model, Authentication authentication, HttpServletRequest request) {
		model.addAttribute("rutaActual", request.getRequestURI());
		int cantidad = AlertaController.calcularCantidad(authentication, insumoRepository, loteRepository,
				productoRepository, umbralStockBajoProducto, LocalDate.now(clock));
		if (esAdministrador(authentication)) {
			cantidad += (int) ventaRepository.countByEstado(EstadoVenta.PENDIENTE_AUTORIZACION);
			cantidad += (int) ordenCompraRepository.countByEstado(com.bakerstock.dominio.EstadoOrdenCompra.PENDIENTE_AUTORIZACION);
		}
		if (esAlmacenista(authentication)) {
			cantidad += (int) ordenCompraRepository.countByEstado(com.bakerstock.dominio.EstadoOrdenCompra.AUTORIZADA);
		}
		model.addAttribute("alertasCount", cantidad);
		model.addAttribute("ventasPendientesCount", esAdministrador(authentication)
				? ventaRepository.countByEstado(EstadoVenta.PENDIENTE_AUTORIZACION) : 0);
		model.addAttribute("ordenesPendientesCount", esAdministrador(authentication)
				? ordenCompraRepository.countByEstado(com.bakerstock.dominio.EstadoOrdenCompra.PENDIENTE_AUTORIZACION) : 0);
		boolean esAlmacenista = authentication != null && authentication.isAuthenticated()
				&& authentication.getAuthorities().stream().anyMatch(a -> "ROLE_ALMACENISTA".equals(a.getAuthority()));
		model.addAttribute("ordenesPorRecibirCount", esAlmacenista
				? ordenCompraRepository.countByEstado(com.bakerstock.dominio.EstadoOrdenCompra.AUTORIZADA) : 0);
	}

	private static boolean esAdministrador(Authentication authentication) {
		return authentication != null && authentication.isAuthenticated()
				&& authentication.getAuthorities().stream().anyMatch(a -> "ROLE_ADMINISTRADOR".equals(a.getAuthority()));
	}

	private static boolean esAlmacenista(Authentication authentication) {
		return authentication != null && authentication.isAuthenticated()
				&& authentication.getAuthorities().stream().anyMatch(a -> "ROLE_ALMACENISTA".equals(a.getAuthority()));
	}
}