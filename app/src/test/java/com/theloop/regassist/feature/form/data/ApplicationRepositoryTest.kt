package com.theloop.regassist.feature.form.data

import com.theloop.regassist.feature.form.domain.ApplicationStatus
import com.theloop.regassist.feature.form.domain.FinanceInsuranceStep
import com.theloop.regassist.feature.form.domain.Form20
import com.theloop.regassist.feature.form.domain.FormStep
import com.theloop.regassist.feature.form.domain.OwnerDetails
import com.theloop.regassist.feature.form.domain.OwnerStep
import com.theloop.regassist.feature.form.domain.validForm
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ApplicationRepositoryTest {

    private val dao = FakeApplicationDao()
    private var now = 100L
    private val repository = ApplicationRepository(dao) { now }

    @Test
    fun `a saved form reads back unchanged`() = runTest {
        val id = repository.save(null, validForm, FinanceInsuranceStep)

        val saved = repository.get(id)!!

        assertEquals(validForm, saved.form)
        assertEquals(FinanceInsuranceStep, saved.step)
    }

    @Test
    fun `a new application waits for documents, recorded as its first status`() = runTest {
        val id = repository.save(null, validForm, OwnerStep)

        val saved = repository.get(id)!!

        assertEquals(ApplicationStatus.DocumentsPending, saved.status)
        assertEquals(listOf(StatusChange(ApplicationStatus.DocumentsPending, 100)), saved.history)
    }

    @Test
    fun `saving with an id updates that form and keeps its status`() = runTest {
        val id = repository.save(null, Form20(), OwnerStep)
        repository.setStatus(id, ApplicationStatus.InReview)
        now = 200

        repository.save(id, validForm, FormStep.Review)

        val saved = repository.observeAll().first().single()
        assertEquals(validForm, saved.form)
        assertEquals(ApplicationStatus.InReview, saved.status)
        assertEquals(200, saved.updatedAt)
    }

    @Test
    fun `changing the status records each change in order`() = runTest {
        val id = repository.save(null, validForm, FormStep.Review)
        now = 200
        repository.setStatus(id, ApplicationStatus.FormGenerated)
        now = 300
        repository.setStatus(id, ApplicationStatus.SubmittedToRto)

        val saved = repository.get(id)!!

        assertEquals(ApplicationStatus.SubmittedToRto, saved.status)
        assertEquals(
            listOf(
                StatusChange(ApplicationStatus.DocumentsPending, 100),
                StatusChange(ApplicationStatus.FormGenerated, 200),
                StatusChange(ApplicationStatus.SubmittedToRto, 300),
            ),
            saved.history,
        )
    }

    @Test
    fun `setting the current status again records nothing`() = runTest {
        val id = repository.save(null, validForm, FormStep.Review)

        repository.setStatus(id, ApplicationStatus.DocumentsPending)

        assertEquals(1, repository.get(id)!!.history.size)
    }

    @Test
    fun `lists the most recently changed application first`() = runTest {
        dao.insertApplication(Form20(owner = OwnerDetails(fullName = "Older")), updatedAt = 1)
        dao.insertApplication(Form20(owner = OwnerDetails(fullName = "Newer")), updatedAt = 2)

        val names = repository.observeAll().first().map { it.form.owner.fullName }

        assertEquals(listOf("Newer", "Older"), names)
    }

    @Test
    fun `keeps the stored step key for the form to match against the config`() = runTest {
        val id = dao.create(ApplicationEntity(form = "{}", step = "Removed", status = "InReview", updatedAt = 0))
        assertEquals(FormStep("Removed"), repository.get(id)!!.step)
    }

    @Test
    fun `an unknown stored status lands in review`() = runTest {
        val id = dao.create(ApplicationEntity(form = "{}", step = "Owner", status = "Removed", updatedAt = 0))
        assertEquals(ApplicationStatus.InReview, repository.get(id)!!.status)
    }

    @Test
    fun `fields missing from a stored form take their defaults`() = runTest {
        val id = dao.create(
            ApplicationEntity(form = """{"owner":{"fullName":"Ravi"}}""", step = "Owner", status = "InReview", updatedAt = 0),
        )
        assertEquals(Form20(owner = OwnerDetails(fullName = "Ravi")), repository.get(id)!!.form)
    }

    @Test
    fun `restore puts a deleted application back with its id, edit time and history`() = runTest {
        val id = repository.save(null, validForm, FormStep.Review)
        now = 200
        repository.setStatus(id, ApplicationStatus.SubmittedToRto)
        val saved = repository.get(id)!!

        repository.delete(id)
        assertNull(repository.get(id))
        assertEquals(0, dao.history.size)
        repository.restore(saved)

        assertEquals(saved, repository.get(id))
    }
}
