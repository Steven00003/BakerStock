package com.bakerstock.web;

import com.bakerstock.dominio.Rol;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

public class UsuarioForm {

	@NotBlank(message = "{validacion.usuario.nombre.obligatorio}")
	private String nombre;

	@NotBlank(message = "{validacion.usuario.correo.obligatorio}")
	@Email(message = "{validacion.usuario.correo.invalido}")
	private String correo;

	@NotNull(message = "{validacion.usuario.rol.obligatorio}")
	private Rol rol;

	/**
	 * NFR-BAK-004: mínimo 8 caracteres con al menos una letra y un número.
	 */
	private String contrasena;

	public String getNombre() {
		return nombre;
	}

	public void setNombre(String nombre) {
		this.nombre = nombre;
	}

	public String getCorreo() {
		return correo;
	}

	public void setCorreo(String correo) {
		this.correo = correo;
	}

	public Rol getRol() {
		return rol;
	}

	public void setRol(Rol rol) {
		this.rol = rol;
	}

	public String getContrasena() {
		return contrasena;
	}

	public void setContrasena(String contrasena) {
		this.contrasena = contrasena;
	}

}
