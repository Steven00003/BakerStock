package com.bakerstock.dominio;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "usuario")
public class Usuario {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(nullable = false)
	private String nombre;

	@Column(nullable = false, unique = true)
	private String correo;

	@Column(name = "contrasena_hash", nullable = false)
	private String contrasenaHash;

	@Enumerated(EnumType.STRING)
	@JdbcTypeCode(SqlTypes.VARCHAR)
	@Column(nullable = false, length = 40)
	private Rol rol;

	@Column(nullable = false)
	private boolean activo;

	@Column(name = "debe_cambiar_contrasena", nullable = false, columnDefinition = "boolean not null default false")
	private boolean debeCambiarContrasena;

	@Column(name = "actualizado_en")
	private LocalDateTime actualizadoEn;

	@Column(name = "creado_en", nullable = false, updatable = false)
	private LocalDateTime creadoEn;

	public Long getId() {
		return id;
	}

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
		this.correo = correo == null ? null : correo.toLowerCase();
	}

	public String getContrasenaHash() {
		return contrasenaHash;
	}

	public void setContrasenaHash(String contrasenaHash) {
		this.contrasenaHash = contrasenaHash;
	}

	public Rol getRol() {
		return rol;
	}

	public void setRol(Rol rol) {
		this.rol = rol;
	}

	public boolean isActivo() {
		return activo;
	}

	public void setActivo(boolean activo) {
		this.activo = activo;
	}

	public boolean isDebeCambiarContrasena() {
		return debeCambiarContrasena;
	}

	public void setDebeCambiarContrasena(boolean debeCambiarContrasena) {
		this.debeCambiarContrasena = debeCambiarContrasena;
	}

	public LocalDateTime getActualizadoEn() {
		return actualizadoEn;
	}

	public void setActualizadoEn(LocalDateTime actualizadoEn) {
		this.actualizadoEn = actualizadoEn;
	}

	public LocalDateTime getCreadoEn() {
		return creadoEn;
	}

	@PrePersist
	void asignarCreadoEn() {
		if (creadoEn == null) {
			creadoEn = LocalDateTime.now(java.time.ZoneId.of("America/Bogota"));
		}
	}

}
