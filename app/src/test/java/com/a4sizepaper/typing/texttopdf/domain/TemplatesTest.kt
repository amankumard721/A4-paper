package com.a4sizepaper.typing.texttopdf.domain

import android.app.Application
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [28])
class TemplatesTest {
    @Test fun everySituationFillsFieldsThatAreOnThePage() {
        assertEquals(Templates.all.size, Templates.all.map { it.id }.toSet().size)
        assertTrue(Templates.all.map { it.id }.containsAll(templateSituations.keys))
        for (template in Templates.all) for (hindi in listOf(true, false)) {
            val onPage = template.fields(hindi).map { it.key }.toSet()
            for (situation in template.situations) assertTrue("${template.id}: ${situation.keys - onPage}", onPage.containsAll(situation.keys))
            assertEquals(template.id, template.fields(true).map { it.key }.toSet(), onPage)
        }
    }

    @Test fun nothingFromTheTemplateLanguageReachesThePage() {
        val out = File("build/templates").apply { mkdirs() }
        for (template in Templates.all) for (hindi in listOf(true, false)) {
            template.situations.ifEmpty { listOf(null) }.forEachIndexed { index, situation ->
                val content = template.content(hindi, situation?.values(hindi).orEmpty())
                assertFalse(template.id, content.contains("{{") || content.contains("**"))
                assertEquals("doc", JSONObject(content).getString("type"))
                File(out, "${template.id}-${if (hindi) "hi" else "en"}-$index.json").writeText(content)
            }
        }
    }

    @Test fun typedTextIsUsedAsTyped() {
        val content = Templates.all.first { it.id == "bank" }.content(false, mapOf("name" to "A \$1 {{x}} Kumar", "bank" to "  "))
        assertTrue(content.contains("A \$1 {{x}} Kumar"))
        assertTrue(content.contains("[Bank name]"))
    }
}
