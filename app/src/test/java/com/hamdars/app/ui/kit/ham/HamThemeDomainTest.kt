package com.hamdars.app.ui.kit.ham

import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.hamdars.app.ui.theme.HamDomain
import com.hamdars.app.ui.theme.HamPalettes
import com.hamdars.app.ui.theme.domainAccents
import com.hamdars.app.ui.theme.HamdarsTheme
import com.hamdars.app.ui.theme.DomainAccents
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class HamThemeDomainTest {

    @Test
    fun lightTheme_domainAccents_resolvesCorrectly() {
        // Test DomainAccents.Light directly
        val accents = DomainAccents.Light
        
        // Study domain
        assertEquals(HamPalettes.light.primary, accents.primary(HamDomain.Study))
        assertEquals(HamPalettes.light.primaryContainer, accents.primaryContainer(HamDomain.Study))
        assertEquals(HamPalettes.light.onPrimaryContainer, accents.onPrimaryContainer(HamDomain.Study))
        
        // Personal domain
        assertEquals(HamPalettes.light.tertiary, accents.primary(HamDomain.Personal))
        assertEquals(HamPalettes.light.tertiaryContainer, accents.primaryContainer(HamDomain.Personal))
        assertEquals(HamPalettes.light.onTertiaryContainer, accents.onPrimaryContainer(HamDomain.Personal))
        
        // Work domain
        assertEquals(Color(0xFF3A4F6A), accents.primary(HamDomain.Work))
        assertEquals(Color(0xFFE8EDF2), accents.primaryContainer(HamDomain.Work))
        assertEquals(Color(0xFF1A1A2E), accents.onPrimaryContainer(HamDomain.Work))
    }

    @Test
    fun darkTheme_domainAccents_resolvesCorrectly() {
        // Test DomainAccents.Dark directly
        val accents = DomainAccents.Dark
        
        // Study domain
        assertEquals(HamPalettes.dark.primary, accents.primary(HamDomain.Study))
        assertEquals(HamPalettes.dark.primaryContainer, accents.primaryContainer(HamDomain.Study))
        assertEquals(HamPalettes.dark.onPrimaryContainer, accents.onPrimaryContainer(HamDomain.Study))
        
        // Personal domain
        assertEquals(HamPalettes.dark.tertiary, accents.primary(HamDomain.Personal))
        assertEquals(HamPalettes.dark.tertiaryContainer, accents.primaryContainer(HamDomain.Personal))
        assertEquals(HamPalettes.dark.onTertiaryContainer, accents.onPrimaryContainer(HamDomain.Personal))
        
        // Work domain
        assertEquals(Color(0xFF7BA8D4), accents.primary(HamDomain.Work))
        assertEquals(Color(0xFF2C3E50), accents.primaryContainer(HamDomain.Work))
        assertEquals(Color(0xFFE3F2FD), accents.onPrimaryContainer(HamDomain.Work))
    }

    @Test
    fun lightAndDarkWorkAccents_areDifferent() {
        val lightAccents = DomainAccents.Light
        val darkAccents = DomainAccents.Dark
        
        assertNotEquals(
            lightAccents.primary(HamDomain.Work),
            darkAccents.primary(HamDomain.Work)
        )
        assertNotEquals(
            lightAccents.primaryContainer(HamDomain.Work),
            darkAccents.primaryContainer(HamDomain.Work)
        )
        assertNotEquals(
            lightAccents.onPrimaryContainer(HamDomain.Work),
            darkAccents.onPrimaryContainer(HamDomain.Work)
        )
    }
}