package org.fossify.contacts.dialogs

import androidx.appcompat.app.AlertDialog
import org.fossify.commons.extensions.getAlertDialogBuilder
import org.fossify.commons.extensions.setupDialogStuff
import org.fossify.commons.extensions.toast
import org.fossify.commons.helpers.ContactsHelper
import org.fossify.commons.helpers.ensureBackgroundThread
import org.fossify.commons.models.contacts.ContactSource
import org.fossify.contacts.R
import org.fossify.contacts.activities.SimpleActivity
import org.fossify.contacts.databinding.DialogImportContactsBinding
import org.fossify.contacts.extensions.getContactSourceTitles
import org.fossify.contacts.extensions.getNewContactSource
import org.fossify.contacts.extensions.showContactSourcePicker
import org.fossify.contacts.helpers.VcfImporter
import org.fossify.contacts.helpers.VcfImporter.ImportResult.IMPORT_FAIL

class ImportContactsDialog(val activity: SimpleActivity, val path: String, private val callback: (refreshView: Boolean) -> Unit) {
    private var targetContactSource: ContactSource? = null
    private var ignoreClicks = false

    init {
        val binding = DialogImportContactsBinding.inflate(activity.layoutInflater).apply {
            ContactsHelper(activity).getSaveableContactSources { sources ->
                val contactSource = activity.getNewContactSource(sources) ?: return@getSaveableContactSources
                val title = activity.getContactSourceTitles(sources).getValue(contactSource.getFullIdentifier())
                activity.runOnUiThread {
                    targetContactSource = contactSource
                    importContactsTitle.setText(title)
                }
            }

            importContactsTitle.setOnClickListener {
                activity.showContactSourcePicker(targetContactSource) { newSource, title ->
                    targetContactSource = newSource
                    importContactsTitle.setText(title)
                }
            }
        }

        activity.getAlertDialogBuilder()
            .setPositiveButton(org.fossify.commons.R.string.ok, null)
            .setNegativeButton(org.fossify.commons.R.string.cancel, null)
            .apply {
                activity.setupDialogStuff(binding.root, this, R.string.import_contacts) { alertDialog ->
                    alertDialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                        val contactSource = targetContactSource
                        if (ignoreClicks || contactSource == null) {
                            return@setOnClickListener
                        }

                        ignoreClicks = true
                        activity.toast(org.fossify.commons.R.string.importing)
                        ensureBackgroundThread {
                            val result = VcfImporter(activity).importContacts(path, contactSource)
                            handleParseResult(result)
                            alertDialog.dismiss()
                        }
                    }
                }
            }
    }

    private fun handleParseResult(result: VcfImporter.ImportResult) {
        activity.toast(
            when (result) {
                VcfImporter.ImportResult.IMPORT_OK -> org.fossify.commons.R.string.importing_successful
                VcfImporter.ImportResult.IMPORT_PARTIAL -> org.fossify.commons.R.string.importing_some_entries_failed
                else -> org.fossify.commons.R.string.importing_failed
            }
        )
        callback(result != IMPORT_FAIL)
    }
}
