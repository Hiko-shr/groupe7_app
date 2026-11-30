package com.example.groupe7app.model.validation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class LoginValidatorTest {

    @Test
    fun correoVacio_daError() {
        assertEquals("Ingresa tu correo", LoginValidator.validarCorreo("  "))
    }

    @Test
    fun correoSinFormato_daError() {
        assertNotNull(LoginValidator.validarCorreo("tecnico.teqmed.cl"))
        assertNotNull(LoginValidator.validarCorreo("tecnico@teqmed"))
    }

    @Test
    fun correoValido_noDaError() {
        assertNull(LoginValidator.validarCorreo("tecnico@teqmed.cl"))
        assertNull(LoginValidator.validarCorreo("  tecnico@teqmed.cl  "))   // se ignoran los espacios
    }

    @Test
    fun claveVacia_daError() {
        assertEquals("Ingresa tu contraseña", LoginValidator.validarClave(""))
    }

    @Test
    fun claveCorta_daError() {
        assertEquals("Mínimo 8 caracteres", LoginValidator.validarClave("Teq123"))
    }

    @Test
    fun claveDe8_esValida() {
        assertNull(LoginValidator.validarClave("Teq12345"))
    }
}
