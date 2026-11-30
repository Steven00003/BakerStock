package com.bakerstock.web;

import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class SaludController {

	@GetMapping(value = "/salud", produces = MediaType.TEXT_PLAIN_VALUE)
	public String salud() {
		return "OK";
	}
}
