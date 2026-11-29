package com.ahmedtaha.hydrate

import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element

/** Ensures every translatable string/plural/array in `values/` has an Arabic entry with all 6 CLDR plural forms. */
class StringResourcesTest {
  @Test
  fun valuesAndValuesAr_haveMatchingKeysAndArabicPluralForms() {
    val resDir = File("src/main/res").takeIf { it.isDirectory } ?: File("app/src/main/res")
    val enDoc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(File(resDir, "values/strings.xml"))
    val arDoc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(File(resDir, "values-ar/strings.xml"))

    val enEntries = entries(enDoc.documentElement)
    val arEntries = entries(arDoc.documentElement)

    assertEquals("Missing Arabic translations", emptySet<Pair<String, String>>(), enEntries.keys - arEntries.keys)
    assertEquals("Unexpected extra Arabic translations", emptySet<Pair<String, String>>(), arEntries.keys - enEntries.keys)

    val expectedArabicPlurals = setOf("zero", "one", "two", "few", "many", "other")
    for ((key, element) in arEntries) {
      if (key.first == "plurals") {
        val forms = mutableSetOf<String>()
        val items = element.getElementsByTagName("item")
        for (i in 0 until items.length) {
          forms.add((items.item(i) as Element).getAttribute("quantity"))
        }
        assertEquals("Arabic plural forms for ${key.second}", expectedArabicPlurals, forms)
      }
      if (key.first == "string-array") {
        val enCount = enEntries.getValue(key).getElementsByTagName("item").length
        val arCount = element.getElementsByTagName("item").length
        assertTrue("Arabic string-array ${key.second} count $arCount < English $enCount", arCount >= enCount)
      }
    }
  }

  private fun entries(root: Element): Map<Pair<String, String>, Element> {
    val result = linkedMapOf<Pair<String, String>, Element>()
    val children = root.childNodes
    for (i in 0 until children.length) {
      val node = children.item(i) as? Element ?: continue
      if (node.getAttribute("translatable") == "false") continue
      result[(node.tagName to node.getAttribute("name"))] = node
    }
    return result
  }
}
