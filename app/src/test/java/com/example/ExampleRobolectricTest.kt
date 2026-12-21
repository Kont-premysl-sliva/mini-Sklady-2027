package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.EditableContractTemplate
import com.example.utils.PdfGenerator
import com.example.utils.RentalContractData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ExampleRobolectricTest {

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("Minisklady", appName)
  }

  @Test
  fun `contract pdf layout enlarges font and fills both pages without empty gaps`() {
    val sample = RentalContractData(
      najemceJmeno = "Jan Novák s.r.o.",
      najemceAdresa = "Nádražní 120/4, 702 00 Ostrava",
      najemceIco = "08678669",
      najemceTelefon = "+420 777 123 456",
      najemceEmail = "jan@novak.cz",
      cipCislo = "042",
      cipPocetKs = "1",
      velikostKontejneru = "M",
      dobaNajmu = "01.01.2026 – neurčito",
      oznaceniKontejneru = "A04 (#042)",
      cenaNajmu = "2 990,- Kč"
    )
    val tpl = EditableContractTemplate.default()

    val withBg = PdfGenerator.solveContractLayout(sample, tpl, includeLetterhead = true)
    val withBgMetrics = PdfGenerator.computeLayoutMetrics(includeLetterhead = true)
    val bgInfo = "fs=${withBg.bodyFontSize}, p1=${withBg.measuredPage1EndY}/${withBgMetrics.page1BottomY}, p2=${withBg.measuredPage2EndY}/${withBgMetrics.page2BottomY}, lh1=${withBg.page1Spacing.lineHeight}, lh2=${withBg.page2Spacing.lineHeight}"
    assertTrue("Expected larger font with letterhead ($bgInfo)", withBg.bodyFontSize >= 9.6f)
    assertTrue("Page 1 must fit above footer ($bgInfo)", withBg.measuredPage1EndY <= withBgMetrics.page1BottomY)
    assertTrue("Page 1 must fill sheet without blank bottom gap ($bgInfo)", withBg.measuredPage1EndY >= 760f)
    assertTrue("Page 2 must fit above footer ($bgInfo)", withBg.measuredPage2EndY <= withBgMetrics.page2BottomY)
    assertTrue("Page 2 must fill sheet without blank bottom gap ($bgInfo)", withBg.measuredPage2EndY >= 760f)

    val plain = PdfGenerator.solveContractLayout(sample, tpl, includeLetterhead = false)
    val plainMetrics = PdfGenerator.computeLayoutMetrics(includeLetterhead = false)
    val plainInfo = "fs=${plain.bodyFontSize}, p1=${plain.measuredPage1EndY}/${plainMetrics.page1BottomY}, p2=${plain.measuredPage2EndY}/${plainMetrics.page2BottomY}, lh1=${plain.page1Spacing.lineHeight}, lh2=${plain.page2Spacing.lineHeight}"
    assertTrue("Expected larger font without letterhead ($plainInfo)", plain.bodyFontSize >= 9.8f)
    assertTrue("Plain Page 1 must fit ($plainInfo)", plain.measuredPage1EndY <= plainMetrics.page1BottomY)
    assertTrue("Plain Page 1 must fill sheet ($plainInfo)", plain.measuredPage1EndY >= 770f)
    assertTrue("Plain Page 2 must fit ($plainInfo)", plain.measuredPage2EndY <= plainMetrics.page2BottomY)
    assertTrue("Plain Page 2 must fill sheet ($plainInfo)", plain.measuredPage2EndY >= 770f)

    // Custom longer template must still remain strictly on 2 pages without overflowing footers
    val extendedTpl = tpl.copy(
      article6Paragraphs = tpl.article6Paragraphs +
        "Smluvní strany dále sjednávají doplňkové ujednání o elektronickém doručování písemností na e-mailovou adresu uvedenou v záhlaví této smlouvy."
    )
    val extended = PdfGenerator.solveContractLayout(sample, extendedTpl, includeLetterhead = true)
    val extInfo = "fs=${extended.bodyFontSize}, p1=${extended.measuredPage1EndY}/${withBgMetrics.page1BottomY}, p2=${extended.measuredPage2EndY}/${withBgMetrics.page2BottomY}"
    assertTrue("Extended contract Page 1 must stay above footer ($extInfo)", extended.measuredPage1EndY <= withBgMetrics.page1BottomY)
    assertTrue("Extended contract Page 2 must stay above footer ($extInfo)", extended.measuredPage2EndY <= withBgMetrics.page2BottomY)
    assertTrue("Extended contract Page 1 must fill sheet ($extInfo)", extended.measuredPage1EndY >= 750f)
    assertTrue("Extended contract Page 2 must fill sheet ($extInfo)", extended.measuredPage2EndY >= 750f)
  }
}
