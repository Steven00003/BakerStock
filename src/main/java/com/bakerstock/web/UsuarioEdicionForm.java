package com.bakerstock.web;

import com.bakerstock.dominio.Rol;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public class UsuarioEdicionForm {

	@NotBlank(message = "{validacion.usuario.nombre.obligatorio}")
	private String nombre;

	@NotNull(message = "{validacion.usuario.rol.obligatorio}")
	private Rol rol;

	public String getNombre() {
		return nombre;
	}

	public void setNombre(String nombre) {
		this.nombre = nombre;
	}

	public Rol getRol() {
		return rol;
	}

	public void setRol(Rol rol) {
		this.rol = rol;
	}
}