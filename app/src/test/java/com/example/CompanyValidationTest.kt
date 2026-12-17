package com.example

import com.example.core.model.AccountingPeriodDraft
import com.example.core.model.CalendarDay
import com.example.core.model.CompanyDraft
import com.example.core.model.CompanyValidator
import com.example.core.model.TaxProfileDraft
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CompanyValidationTest {

    @Test
    fun `CalendarDay handles leap years, epoch roundtrip, and invalid dates`() {
        val leap = CalendarDay.parseIsoOrNull("2024-02-29")
        assertNotNull(leap)
        assertEquals("2024-02-29", leap!!.formatIso())

        assertNull(CalendarDay.parseIsoOrNull("2025-02-29"))
        assertNull(CalendarDay.parseIsoOrNull("2100-02-29"))
        assertNull(CalendarDay.parseIsoOrNull("2026-13-01"))
        assertNull(CalendarDay.parseIsoOrNull("not-a-date"))

        val q1Start = CalendarDay.of(2026, 1, 1)
        val q1End = CalendarDay.of(2026, 3, 31)
        assertTrue(q1Start < q1End)
        assertEquals(89L, q1End.epochDay - q1Start.epochDay)
    }

    @Test
    fun `CompanyValidator accepts optional blanks and rejects invalid fields`() {
        assertNull(
            CompanyValidator.validateCompanyDraft(
                CompanyDraft(
                    legalName = "Delta Logistics LLC",
                    code = "DELTA01",
                ),
            ),
        )

        assertNotNull(CompanyValidator.validateCompanyDraft(CompanyDraft(legalName = "A", code = "DELTA01")))
        assertNotNull(CompanyValidator.validateCompanyDraft(CompanyDraft(legalName = "Delta Logistics LLC", code = "X")))
        assertNotNull(CompanyValidator.validateCompanyDraft(CompanyDraft(legalName = "Delta Logistics LLC", code = "BAD CODE!")))
        assertNotNull(
            CompanyValidator.validateCompanyDraft(
                CompanyDraft(legalName = "Delta Logistics LLC", code = "DELTA01", baseCurrencyCode = "EGP1"),
            ),
        )
        assertNotNull(
            CompanyValidator.validateCompanyDraft(
                CompanyDraft(legalName = "Delta Logistics LLC", code = "DELTA01", taxRegistrationNumber = "12345"),
            ),
        )
        assertNotNull(
            CompanyValidator.validateCompanyDraft(
                CompanyDraft(legalName = "Delta Logistics LLC", code = "DELTA01", vatRegistrationNumber = "12345678A"),
            ),
        )
        assertNotNull(
            CompanyValidator.validateCompanyDraft(
                CompanyDraft(legalName = "Delta Logistics LLC", code = "DELTA01", contactEmail = "invalid-email"),
            ),
        )
        assertNotNull(
            CompanyValidator.validateCompanyDraft(
                CompanyDraft(
                    legalName = "Delta Logistics LLC",
                    code = "DELTA01",
                    fiscalYearStartMonth = 2,
                    fiscalYearStartDay = 30,
                ),
            ),
        )
    }

    @Test
    fun `CompanyValidator validates period and tax profile drafts`() {
        val (validDates, err) = CompanyValidator.validatePeriodDraft(
            AccountingPeriodDraft(
                fiscalYearLabel = "FY 2026",
                periodName = "Q1 2026",
                startDateIso = "2026-01-01",
                endDateIso = "2026-03-31",
            ),
        )
        assertNull(err)
        assertNotNull(validDates)

        val (reversedDates, revErr) = CompanyValidator.validatePeriodDraft(
            AccountingPeriodDraft(
                fiscalYearLabel = "FY 2026",
                periodName = "Bad",
                startDateIso = "2026-04-01",
                endDateIso = "2026-03-31",
            ),
        )
        assertNull(reversedDates)
        assertNotNull(revErr)

        assertNull(CompanyValidator.validateTaxProfileDraft(TaxProfileDraft()))
        assertNotNull(CompanyValidator.validateTaxProfileDraft(TaxProfileDraft(taxRegistrationNumber = "999")))
    }
}
