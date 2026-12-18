package com.brewledger.app.ui.i18n

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AppStringsTest {

    @Test
    fun appStringsIsInterfaceWithZeroConstructorArgsToAvoidDex255Limit() {
        assertTrue(AppStrings::class.java.isInterface)
        assertEquals(0, AppStrings::class.java.constructors.size)
    }

    @Test
    fun allLocalesLoadAndExposeCoreAndNewStrings() {
        for (lang in AppLanguage.entries) {
            val s = stringsForLanguage(lang)
            assertEquals(lang, s.language)
            assertTrue(s.scanBagTitle.isNotBlank())
            assertTrue(s.meticulousAutoBrew.isNotBlank())
            assertTrue(s.sinceBrewPrefix.isNotBlank())
        }
        assertEquals("AutoExtraction", stringsForLanguage(AppLanguage.FRENCH).meticulousAutoBrew)
        AppLanguage.entries.forEach { lang ->
            val st = stringsForLanguage(lang)
            assertTrue(st.filterSwirlRitualTitle.isNotBlank())
            assertTrue(!st.filterSwirlRitualBody.lowercase().contains("stir"))
            listOf(
                st.brewReminderTitle,
                st.meticulousLogsTab,
                st.meticulousProfilesTab,
                st.meticulousBrowseCommunityCta,
                st.meticulousCommunitySubtitle,
                st.meticulousImportByLinkHint,
                st.meticulousImportProfileCta,
                st.meticulousSaveToMachineLabel,
                st.meticulousSyncMachineCta,
                st.meticulousImportProfileJsonCta,
                st.meticulousImportShotJsonCta,
                st.meticulousPushToMachineCta,
                st.profileTempLabel,
                st.profileYieldCalcTitle,
                st.profileTargetWeightLabel,
                st.profileVariablesTitle,
                st.profileStagesTitle,
                st.profileStageTempDeltaLabel,
                st.profileExitTriggersLabel,
                st.profileLimitsLabel
            ).forEach { value ->
                assertTrue("Expected non-blank string for $lang", value.isNotBlank())
            }
        }
    }
}
