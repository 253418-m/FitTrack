package com.upchiapas.fittrack

import android.graphics.Bitmap
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import androidx.test.platform.app.InstrumentationRegistry
import com.upchiapas.fittrack.features.auth.domain.Role
import com.upchiapas.fittrack.features.auth.domain.SessionState
import com.upchiapas.fittrack.features.auth.presentation.RootViewModel
import java.io.File
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test

class AdminRealApiInstrumentedTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test fun androidAdminManagesSyntheticAccountsOnIsolatedApi() {
        val args = InstrumentationRegistry.getArguments()
        assumeTrue("Requiere API P09 aislada", args.getString("p09f") == "true")
        lateinit var root: RootViewModel
        compose.runOnIdle { root = ViewModelProvider(compose.activity)[RootViewModel::class.java] }
        compose.runOnIdle { root.signOut() }
        waitText("Iniciar sesión")
        field("Correo electrónico", requireNotNull(args.getString("adminEmail")))
        field("Contraseña", requireNotNull(args.getString("adminPassword")))
        click("Iniciar sesión")
        waitText("Cupos por rol")
        val admin = root.state.value as SessionState.Authenticated
        assertEquals(Role.ADMIN, admin.user.role)
        compose.onNodeWithText("Calculadora").assertDoesNotExist()
        compose.onNodeWithText("Rutinas").assertDoesNotExist()
        val initialOccupancy = occupiedSlots()
        assertEquals(2, initialOccupancy.size)
        capture("ADMIN-01")

        val suffix = System.currentTimeMillis().toString()
        val athlete = "Atleta QA $suffix"
        val trainer = "Entrenador QA $suffix"
        click("Registrar usuario")
        waitText("Nombre completo")
        capture("ADMIN-03")
        register(athlete, "athlete-$suffix@example.com", trainer = false)
        assertEquals(admin, root.state.value)
        click("Registrar otra cuenta")
        register(trainer, "trainer-$suffix@example.com", trainer = true)

        click("Usuarios")
        waitText("Buscar usuarios")
        field("Buscar usuarios", suffix)
        click("Atletas")
        waitText(athlete)
        compose.onNodeWithText(trainer).assertDoesNotExist()
        capture("ADMIN-02")
        click(athlete)
        waitText("Información de la cuenta")
        capture("ADMIN-04")
        click("Reenviar enlace de activación")
        waitText("¿Reenviar enlace?")
        capture("ADMIN-05")
        click("Reenviar enlace")
        compose.waitUntil(35_000) { compose.onAllNodesWithText("¿Reenviar enlace?").fetchSemanticsNodes().isEmpty() }
        waitText("Información de la cuenta")
        click("Desactivar cuenta")
        waitText("Motivo (obligatorio)")
        capture("ADMIN-06")
        field("Motivo (obligatorio)", "Prueba de baja P09.F")
        click("Desactivar cuenta", last = true)
        waitText("Reactivar cuenta")
        click("Reactivar cuenta")
        waitText("Motivo (obligatorio)")
        capture("ADMIN-07")
        field("Motivo (obligatorio)", "Prueba de reactivación P09.F")
        click("Reactivar cuenta", last = true)
        waitText("Reenviar enlace de activación")

        click("Inicio")
        waitText("Cupos por rol")
        compose.waitUntil(35_000) { occupiedSlots() == initialOccupancy.map { it + 1 } }
        compose.onNodeWithContentDescription("Ajustes").performClick()
        waitText("Contáctame")
        capture("ADMIN-08")
        click("Contáctame")
        waitText("Asunto")
        compose.onNodeWithContentDescription("Volver").performClick()
        click("Cerrar sesión")
        click("Cerrar sesión", last = true)
        waitText("Iniciar sesión")
        assertTrue(root.state.value is SessionState.SignedOut)
        compose.onNodeWithText("Crear cuenta", substring = true).assertDoesNotExist()
        compose.onNodeWithText("Cupos por rol").assertDoesNotExist()

        fun loginAgain() {
            field("Correo electrónico", requireNotNull(args.getString("adminEmail")))
            field("Contraseña", requireNotNull(args.getString("adminPassword")))
            click("Iniciar sesión")
            waitText("Cupos por rol")
        }
        loginAgain()
        compose.onNodeWithContentDescription("Ajustes").performClick()
        click("Configuración biométrica")
        waitText("Biometría")
        compose.onNodeWithContentDescription("Volver").performClick()
        click("Olvidar cuenta en este dispositivo")
        click("Olvidar cuenta")
        waitText("Iniciar sesión")
        assertTrue(root.state.value is SessionState.SignedOut)
        compose.onNodeWithText("Acceder con biometría").assertDoesNotExist()
        loginAgain()
        assertEquals(Role.ADMIN, (root.state.value as SessionState.Authenticated).user.role)
        compose.runOnIdle { root.signOut() }
        waitText("Iniciar sesión")
    }

    private fun occupiedSlots(): List<Int> =
        compose.onAllNodesWithText(" de ", substring = true).fetchSemanticsNodes()
            .flatMap { it.config.getOrNull(SemanticsProperties.Text).orEmpty() }
            .mapNotNull { Regex("""^(\d+) de \d+$""").matchEntire(it.text)?.groupValues?.get(1)?.toInt() }

    private fun register(name: String, email: String, trainer: Boolean) {
        field("Nombre completo", name)
        field("Correo electrónico", email)
        if (trainer) click("Entrenador")
        click("Registrar usuario", last = true)
        waitText("Cuenta registrada")
        compose.onNodeWithText("Folio:", substring = true).assertExists()
    }

    private fun waitText(text: String) = compose.waitUntil(35_000) {
        compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
    }

    private fun field(label: String, value: String) {
        val node = compose.onAllNodes(hasText(label) and hasSetTextAction()).onLast()
        runCatching { node.performScrollTo() }
        node.performTextReplacement(value)
    }

    private fun click(text: String, last: Boolean = false) {
        val matcher = hasText(text) and hasClickAction()
        compose.waitUntil(35_000) { compose.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty() }
        val node = if (last) compose.onAllNodes(matcher).onLast() else compose.onAllNodes(matcher).onFirst()
        runCatching { node.performScrollTo() }
        node.performSemanticsAction(SemanticsActions.OnClick) { it() }
    }

    private fun capture(name: String) {
        compose.waitForIdle()
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val dir = File(requireNotNull(context.getExternalFilesDir(null)), "p09f").apply { mkdirs() }
        File(dir, "$name.png").outputStream().use {
            val screenshot = requireNotNull(instrumentation.uiAutomation.takeScreenshot())
            assertTrue(screenshot.compress(Bitmap.CompressFormat.PNG, 100, it))
        }
    }
}
