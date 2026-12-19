package org.fossify.contacts.dialogs

import androidx.appcompat.app.AlertDialog
import org.fossify.commons.extensions.getAlertDialogBuilder
import org.fossify.commons.extensions.getVisibleContactSources
import org.fossify.commons.extensions.setupDialogStuff
import org.fossify.commons.helpers.ContactsHelper
import org.fossify.commons.helpers.SMT_PRIVATE
import org.fossify.commons.helpers.ensureBackgroundThread
import org.fossify.commons.models.contacts.ContactSource
import org.fossify.contacts.activities.SimpleActivity
import org.fossify.contacts.adapters.FilterContactSourcesAdapter
import org.fossify.contacts.databinding.DialogFilterContactSourcesBinding
import org.fossify.contacts.extensions.config
import org.fossify.contacts.extensions.getAccountTypeLabels
import org.fossify.contacts.extensions.getContactCountsBySource

class FilterContactSourcesDialog(val activity: SimpleActivity, private val callback: () -> Unit) {
    private var dialog: AlertDialog? = null
    private val binding = DialogFilterContactSourcesBinding.inflate(activity.layoutInflater)
    private var contactSources = ArrayList<ContactSource>()
    private var contactCounts = emptyMap<String, Int>()
    private var isContactSourcesReady = false
    private var isContactsReady = false

    init {
        ContactsHelper(activity).getContactSources { contactSources ->
            contactSources.mapTo(this@FilterContactSourcesDialog.contactSources) { it.copy() }
            isContactSourcesReady = true
            processDataIfReady()
        }

        ContactsHelper(activity).getContacts(getAll = true) { contacts ->
            ensureBackgroundThread {
                contactCounts = activity.getContactCountsBySource(contacts)
                isContactsReady = true
                processDataIfReady()
            }
        }
    }

    // called from different background threads
    @Synchronized
    private fun processDataIfReady() {
        if (!isContactSourcesReady) {
            return
        }

        val contactSourcesWithCount = ArrayList<ContactSource>()
        for (contactSource in contactSources) {
            val count = if (isContactsReady) {
                contactCounts[contactSource.getFullIdentifier()] ?: 0
            } else {
                -1
            }
            contactSourcesWithCount.add(contactSource.copy(count = count))
        }

        contactSources.clear()
        contactSources.addAll(contactSourcesWithCount)

        val ignoredSources = activity.config.ignoredContactSources
        val selectedIdentifiers = contactSourcesWithCount.map { it.getFullIdentifier() }.toSet() - ignoredSources
        val accountTypeLabels = activity.getAccountTypeLabels(contactSourcesWithCount)
        activity.runOnUiThread {
            binding.filterContactSourcesList.adapter = FilterContactSourcesAdapter(
                activity = activity,
                contactSources = contactSourcesWithCount,
                selectedIdentifiers = selectedIdentifiers,
                accountTypeLabels = accountTypeLabels
            )

            if (dialog == null) {
                activity.getAlertDialogBuilder()
                    .setPositiveButton(org.fossify.commons.R.string.ok) { dialogInterface, i -> confirmContactSources() }
                    .setNegativeButton(org.fossify.commons.R.string.cancel, null)
                    .apply {
                        activity.setupDialogStuff(binding.root, this) { alertDialog ->
                            dialog = alertDialog
                        }
                    }
            }
        }
    }

    private fun confirmContactSources() {
        val selectedContactSources = (binding.filterContactSourcesList.adapter as FilterContactSourcesAdapter).getSelectedContactSources()
        val ignoredContactSources = contactSources.filter { !selectedContactSources.contains(it) }.map {
            if (it.type == SMT_PRIVATE) SMT_PRIVATE else it.getFullIdentifier()
        }.toHashSet()

        if (activity.getVisibleContactSources() != ignoredContactSources) {
            activity.config.ignoredContactSources = ignoredContactSources
            callback()
        }
        dialog?.dismiss()
    }
}
