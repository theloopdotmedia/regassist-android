package com.theloop.regassist.feature.form.data

import com.theloop.regassist.feature.form.domain.FormStatus
import com.theloop.regassist.feature.form.domain.FormStep
import com.theloop.regassist.feature.form.domain.validForm
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FormRepositoryTest {

    private val dao = FakeForm20Dao()
    private val repository = FormRepository(dao)

    @Test
    fun `a saved form reads back unchanged`() = runTest {
        val id = repository.save(null, validForm, FormStep.FinanceInsurance, submitted = false)

        val saved = repository.get(id)!!

        assertEquals(validForm, saved.form)
        assertEquals(FormStep.FinanceInsurance, saved.step)
        assertEquals(FormStatus.Ready, saved.status)
    }

    @Test
    fun `saving with an id updates that form`() = runTest {
        val id = repository.save(null, validForm, FormStep.Owner, submitted = false)

        repository.save(id, validForm, FormStep.Review, submitted = true)

        assertEquals(FormStatus.Submitted, repository.observeAll().first().single().status)
    }

    @Test
    fun `lists the most recently edited form first`() = runTest {
        dao.insert(formEntity(ownerName = "Older", updatedAt = 1))
        dao.insert(formEntity(ownerName = "Newer", updatedAt = 2))

        val names = repository.observeAll().first().map { it.form.owner.name }

        assertEquals(listOf("Newer", "Older"), names)
    }

    @Test
    fun `an unknown stored step opens on the first step`() = runTest {
        val id = dao.insert(formEntity(step = "Removed"))
        assertEquals(FormStep.Owner, repository.get(id)!!.step)
    }

    @Test
    fun `restore puts a deleted form back with its id and edit time`() = runTest {
        val id = repository.save(null, validForm, FormStep.Review, submitted = true)
        val saved = repository.get(id)!!

        repository.delete(id)
        assertNull(repository.get(id))
        repository.restore(saved)

        assertEquals(saved, repository.get(id))
    }
}
