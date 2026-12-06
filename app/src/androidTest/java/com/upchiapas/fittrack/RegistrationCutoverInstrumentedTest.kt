package com.upchiapas.fittrack

import android.graphics.Bitmap
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import androidx.test.platform.app.InstrumentationRegistry
import com.upchiapas.fittrack.features.auth.domain.Role
import com.upchiapas.fittrack.features.auth.domain.SessionState
import com.upchiapas.fittrack.features.auth.presentation.RootViewModel
import java.io.File
import okhttp3.FormBody
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test

class RegistrationCutoverInstrumentedTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test fun publicRegistrationIsGoneAndBothRolesActivateThenUseTheirOwnGraph() {
        val args = InstrumentationRegistry.getArguments()
        assumeTrue("Requiere el banco de pruebas PostgreSQL y SMTP local de P09.G", args.getString("p09g") == "true")
        val origin = "http://127.0.0.1:8000"
        val mailboxKey = requireNotNull(args.getString("mailboxKey"))
        val password = java.util.UUID.randomUUID().toString()
        val http = OkHttpClient.Builder().followRedirects(false).build()
        lateinit var root: RootViewModel
        compose.runOnIdle { root = ViewModelProvider(compose.activity)[RootViewModel::class.java] }
        signOut(root)
        assertOnlyLogin()
        capture("AUTH-01")

        http.newCall(Request.Builder().url("$origin/api/v1/auth/register")
            .post("{".toRequestBody()).build()).execute().use { result ->
            assertEquals(410, result.code)
            assertTrue(result.body?.string().orEmpty().contains("FEATURE_RETIRED"))
        }

        login(requireNotNull(args.getString("adminEmail")), requireNotNull(args.getString("adminPassword")))
        waitText("Cupos por rol")
        val admin = root.state.value as SessionState.Authenticated
        assertEquals(Role.ADMIN, admin.user.role)
        capture("ADMIN")
        val suffix = System.currentTimeMillis().toString()
        val people = listOf(
            Person(Role.ATHLETE, "Atleta", "MEM-", "a$suffix@example.com", "a$suffix"),
            Person(Role.TRAINER, "Entrenador", "CON-", "t$suffix@example.com", "t$suffix")
        )
        click("Registrar usuario")
        for ((index, person) in people.withIndex()) {
            if (index > 0) click("Registrar otra cuenta")
            edit("Nombre completo", "${person.label} QA $suffix")
            edit("Correo electrónico", person.email)
            if (person.role == Role.TRAINER) click("Entrenador")
            click("Registrar usuario")
            waitText("Cuenta registrada")
            compose.onNodeWithText("Folio: ${person.prefix}", substring = true).assertExists()
            assertEquals(admin, root.state.value)
        }

        signOut(root)
        for (person in people) {
            login(person.email, password)
            waitText("Correo o contraseña incorrectos.")
            assertTrue(root.state.value is SessionState.SignedOut)
            activate(http, origin, mailboxKey, person, password)
            login(person.email, password)
            val expected = if (person.role == Role.ATHLETE) "Hoy" else "Atletas"
            waitText(expected)
            assertEquals(person.role, (root.state.value as SessionState.Authenticated).user.role)
            compose.onNodeWithText("Registrar usuario").assertDoesNotExist()
            compose.onNodeWithText("Cupos por rol").assertDoesNotExist()
            if (person.role == Role.ATHLETE) compose.onNodeWithText("Atletas").assertDoesNotExist()
            else compose.onNodeWithText("Hoy").assertDoesNotExist()
            capture(person.role.name)
            signOut(root)
            assertOnlyLogin()
        }
    }

    private fun activate(http: OkHttpClient, origin: String, key: String, person: Person, password: String) {
        val inbox = "$origin/__p09g_mail".toHttpUrl().newBuilder().addQueryParameter("recipient", person.email).build()
        val link = http.newCall(Request.Builder().url(inbox).header("X-P09G-Mailbox", key).build()).execute().use {
            assertEquals(200, it.code)
            requireNotNull(it.body).string().toHttpUrl()
        }
        assertEquals(origin.toHttpUrl().host, link.host)
        assertEquals(origin.toHttpUrl().port, link.port)
        assertEquals("/activate", link.encodedPath)
        val token = requireNotNull(link.queryParameter("token"))
        http.newCall(Request.Builder().url(link).build()).execute().use { assertEquals(200, it.code) }
        val form = FormBody.Builder().add("token", token).add("username", person.username)
            .add("password", password).add("password_confirmation", password).build()
        val cookie = http.newCall(Request.Builder().url("$origin/activate").header("Origin", origin)
            .post(form).build()).execute().use {
            assertEquals(303, it.code)
            assertEquals("/activate/success", it.header("Location"))
            requireNotNull(it.header("Set-Cookie")).substringBefore(';')
        }
        http.newCall(Request.Builder().url("$origin/activate/success").header("Cookie", cookie).build()).execute().use {
            assertEquals(200, it.code)
        }
        http.newCall(Request.Builder().url(link).build()).execute().use { assertEquals(404, it.code) }
    }

    private fun assertOnlyLogin() {
        waitText("Iniciar sesión")
        compose.onNodeWithText("Crear cuenta", substring = true).assertDoesNotExist()
        compose.onNodeWithText("Código de invitación").assertDoesNotExist()
    }

    private fun signOut(root: RootViewModel) {
        compose.runOnIdle { root.signOut() }
        assertOnlyLogin()
    }

    private fun login(email: String, password: String) {
        waitText("Iniciar sesión")
        edit("Correo electrónico", email)
        edit("Contraseña", password)
        click("Iniciar sesión")
    }

    private fun edit(label: String, value: String) {
        val node = compose.onAllNodes(hasText(label) and hasSetTextAction()).onLast()
        runCatching { node.performScrollTo() }
        node.performTextReplacement(value)
    }

    private fun click(label: String) {
        val matcher = hasText(label) and hasClickAction()
        compose.waitUntil(35_000) { compose.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty() }
        val node = compose.onAllNodes(matcher).onLast()
        runCatching { node.performScrollTo() }
        node.performSemanticsAction(SemanticsActions.OnClick) { it() }
    }

    private fun waitText(text: String) {
        try {
            compose.waitUntil(35_000) { compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }
        } catch (_: ComposeTimeoutException) {
            throw AssertionError("P09.G esperaba la etiqueta $text")
        }
    }

    private fun capture(name: String) {
        compose.waitForIdle()
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val folder = File(requireNotNull(instrumentation.targetContext.getExternalFilesDir(null)), "p09g")
        folder.mkdirs()
        val screenshot = if (name == "AUTH-01") {
            // Render the empty form for QA without changing the secure window flag.
            compose.runOnIdle {
                val view = compose.activity.window.decorView
                Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888).also {
                    view.draw(android.graphics.Canvas(it))
                }
            }
        } else {
            requireNotNull(instrumentation.uiAutomation.takeScreenshot())
        }
        File(folder, "$name.png").outputStream().use {
            assertTrue(screenshot.compress(Bitmap.CompressFormat.PNG, 100, it))
        }
    }

    private data class Person(val role: Role, val label: String, val prefix: String, val email: String, val username: String)
}
