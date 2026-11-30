package com.bakerstock.web;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public class CambioContrasenaForm {

	@NotBlank(message = "{validacion.contrasena.actual.obligatoria}")
	private String actual;

	@NotBlank(message = "{validacion.contrasena.nueva.obligatoria}")
	@Pattern(regexp = "^(?=.*[A-Za-z])(?=.*\\d).{10,}$", message = "{validacion.contrasena.nueva.formato}")
	private String nueva;

	@NotBlank(message = "{validacion.contrasena.confirmacion.obligatoria}")
	private String confirmacion;

	public String getActual() {
		return actual;
	}

	public void setActual(String actual) {
		this.actual = actual;
	}

	public String getNueva() {
		return nueva;
	}

	public void setNueva(String nueva) {
		this.nueva = nueva;
	}

	public String getConfirmacion() {
		return confirmacion;
	}

	public void setConfirmacion(String confirmacion) {
		this.confirmacion = confirmacion;
	}
}