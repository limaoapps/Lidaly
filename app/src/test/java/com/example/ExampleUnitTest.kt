package com.example

import com.example.data.Client
import com.example.data.ClientType
import com.example.util.BrazilUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {
    @Test
    fun cnpjValidationAndMask_workForValidAndInvalidInputs() {
        assertTrue(BrazilUtils.isValidCnpj("11.222.333/0001-81"))
        assertTrue(BrazilUtils.isValidCnpj("11222333000181"))
        assertFalse(BrazilUtils.isValidCnpj("11222333000182"))
        assertFalse(BrazilUtils.isValidCnpj("11111111111111"))
        assertFalse(BrazilUtils.isValidCnpj("112223330001"))

        assertEquals("11.222.333/0001-81", BrazilUtils.formatCnpj("11222333000181"))
        assertEquals("11.222.333/0001-81", BrazilUtils.formatDocument("11222333000181"))
        assertEquals("CNPJ", BrazilUtils.documentLabel("11222333000181"))
    }

    @Test
    fun phoneAndCepMasks_workForLandlineMobileAndCep() {
        assertEquals("(11) 3344-5566", BrazilUtils.formatPhone("1133445566"))
        assertEquals("(11) 98765-4321", BrazilUtils.formatPhone("11987654321"))
        assertEquals("01310-100", BrazilUtils.formatCep("01310100"))
    }

    @Test
    fun clientHelpers_distinguishPfAndPjCorrectly() {
        val pf = Client(
            clientType = ClientType.PF.name,
            fullName = "Maria Oliveira",
            cpf = "12345678909",
        )
        assertFalse(pf.isPjClient())
        assertEquals("Maria Oliveira", pf.displayName())
        assertEquals("CPF", pf.documentTag())
        assertEquals("123.456.789-09", pf.formattedDocument())

        val pj = Client(
            clientType = ClientType.PJ.name,
            fullName = "Construtora Horizonte Ltda",
            tradeName = "Horizonte Engenharia",
            cpf = "11222333000181",
        )
        assertTrue(pj.isPjClient())
        assertEquals("Horizonte Engenharia", pj.displayName())
        assertEquals("CNPJ", pj.documentTag())
        assertEquals("11.222.333/0001-81", pj.formattedDocument())
    }
}

