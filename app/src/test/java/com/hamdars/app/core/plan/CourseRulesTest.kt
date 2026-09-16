package com.hamdars.app.core.plan

import org.junit.Assert.assertEquals
import org.junit.Test

/** Unit tests for the university course rules (Iranian week pairing + study weight). */
class CourseRulesTest {

    @Test fun pairDay_plusTwoWithWrap() {
        // Sat->Mon, Sun->Tue, Mon->Wed, Tue->Thu, Wed->Fri, Thu->Sat, Fri->Sun.
        assertEquals(listOf(2, 3, 4, 5, 6, 0, 1), (0..6).map { CourseRules.pairDay(it) })
    }

    @Test fun isPairedCourse_onlyThreeCredits() {
        assertEquals(false, CourseRules.isPairedCourse(null))
        assertEquals(false, CourseRules.isPairedCourse(0))
        assertEquals(false, CourseRules.isPairedCourse(2))
        assertEquals(true, CourseRules.isPairedCourse(3))
        assertEquals(false, CourseRules.isPairedCourse(4))
    }

    @Test fun studyWeight_growsWithCredits() {
        assertEquals(1.0, CourseRules.studyWeight(0), 0.0)
        assertEquals(1.0, CourseRules.studyWeight(1), 0.0)
        assertEquals(1.25, CourseRules.studyWeight(2), 0.0)
        assertEquals(1.5, CourseRules.studyWeight(3), 0.0)
        assertEquals(1.75, CourseRules.studyWeight(4), 0.0)
    }
}
