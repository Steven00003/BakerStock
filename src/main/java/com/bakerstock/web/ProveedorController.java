package com.bakerstock.web;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.server.ResponseStatusException;

import com.bakerstock.dominio.AccionAuditoria;
import com.bakerstock.dominio.EventoAuditoria;
import com.bakerstock.dominio.Proveedor;
import com.bakerstock.dominio.ResultadoAuditoria;
import com.bakerstock.repositorio.EventoAuditoriaRepository;
import com.bakerstock.repositorio.ProveedorRepository;

import org.springframework.context.MessageSource;
import org.springframework.context.i18n.LocaleContextHolder;

import jakarta.validation.Valid;

@Controller
public class ProveedorController {

	private final ProveedorRepository proveedorRepository;
	private final EventoAuditoriaRepository eventoAuditoriaRepository;
	private final MessageSource mensajes;

	public ProveedorController(ProveedorRepository proveedorRepository,
			EventoAuditoriaRepository eventoAuditoriaRepository,
			MessageSource mensajes) {
		this.proveedorRepository = proveedorRepository;
		this.eventoAuditoriaRepository = eventoAuditoriaRepository;
		this.mensajes = mensajes;
	}

	@GetMapping("/proveedores")
	public String lista(Model model) {
		List<Proveedor> proveedores = proveedorRepository.findAllByOrderByNombreAsc();
		model.addAttribute("proveedores", proveedores);
		return "proveedores/lista";
	}

	@GetMapping("/proveedores/nuevo")
	public String nuevo(Model model) {
		model.addAttribute("formulario", new ProveedorForm());
		return "proveedores/form";
	}

	@PostMapping("/proveedores/nuevo")
	@Transactional
	public String registrar(@Valid @ModelAttribute("formulario") ProveedorForm formulario,
			BindingResult resultado, Authentication autenticacion, Model model) {
		if (resultado.hasErrors()) {
			return "proveedores/form";
		}
		String nit = formulario.getNit().trim();
		if (proveedorRepository.existsByNit(nit)) {
			resultado.rejectValue("nit", "validacion.proveedor.nit.duplicado",
					new Object[] { nit },
					mensajes.getMessage("validacion.proveedor.nit.duplicado", new Object[] { nit },
							LocaleContextHolder.getLocale()));
			return "proveedores/form";
		}
		Proveedor proveedor = new Proveedor();
		proveedor.setNombre(formulario.getNombre().trim());
		proveedor.setNit(nit);
		proveedor.setTelefono(texto(formulario.getTelefono()));
		proveedor.setCorreo(texto(formulario.getCorreo()));
		proveedor.setDireccion(texto(formulario.getDireccion()));
		proveedor.setActivo(true);
		proveedorRepository.save(proveedor);
		eventoAuditoriaRepository.save(EventoAuditoria.registrar(autenticacion.getName(),
				AccionAuditoria.PROVEEDOR_CREADO, ResultadoAuditoria.OK, proveedor.getNombre()));
		return "redirect:/proveedores?creado";
	}

	/**
	 * Formulario de edición de proveedor (función ampliada del Sprint 1). El
	 * Administrador también edita, igual que al crear.
	 */
	@GetMapping("/proveedores/{id}/editar")
	public String editar(@PathVariable("id") Long id, Model model) {
		Proveedor proveedor = proveedorRepository.findById(id)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
		ProveedorForm formulario = new ProveedorForm();
		formulario.setNombre(proveedor.getNombre());
		formulario.setNit(proveedor.getNit());
		formulario.setTelefono(proveedor.getTelefono());
		formulario.setCorreo(proveedor.getCorreo());
		formulario.setDireccion(proveedor.getDireccion());
		model.addAttribute("formulario", formulario);
		model.addAttribute("edicion", true);
		model.addAttribute("proveedorId", proveedor.getId());
		return "proveedores/form";
	}

	/**
	 * Guarda la edición: mantiene la validación del NIT duplicado también al
	 * editar (el propio proveedor conserva su NIT) y audita PROVEEDOR_EDITADO.
	 */
	@PostMapping("/proveedores/{id}/editar")
	@Transactional
	public String guardarEdicion(@PathVariable("id") Long id,
			@Valid @ModelAttribute("formulario") ProveedorForm formulario,
			BindingResult resultado, Authentication autenticacion, Model model) {
		model.addAttribute("edicion", true);
		model.addAttribute("proveedorId", id);
		Proveedor proveedor = proveedorRepository.findById(id)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
		if (resultado.hasErrors()) {
			return "proveedores/form";
		}
		String nit = formulario.getNit().trim();
		Proveedor conNit = proveedorRepository.findByNit(nit)
				.filter(otro -> !otro.getId().equals(id))
				.orElse(null);
		if (conNit != null) {
			resultado.rejectValue("nit", "validacion.proveedor.nit.duplicado",
					new Object[] { nit },
					mensajes.getMessage("validacion.proveedor.nit.duplicado", new Object[] { nit },
							LocaleContextHolder.getLocale()));
			return "proveedores/form";
		}
		proveedor.setNombre(formulario.getNombre().trim());
		proveedor.setNit(nit);
		proveedor.setTelefono(texto(formulario.getTelefono()));
		proveedor.setCorreo(texto(formulario.getCorreo()));
		proveedor.setDireccion(texto(formulario.getDireccion()));
		proveedorRepository.save(proveedor);
		eventoAuditoriaRepository.save(EventoAuditoria.registrar(autenticacion.getName(),
				AccionAuditoria.PROVEEDOR_EDITADO, ResultadoAuditoria.OK, proveedor.getNombre()));
		return "redirect:/proveedores";
	}

	private String texto(String valor) {
		return (valor == null || valor.isBlank()) ? null : valor.trim();
	}

}
