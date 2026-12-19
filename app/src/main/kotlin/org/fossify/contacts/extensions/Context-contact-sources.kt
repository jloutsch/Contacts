package org.fossify.contacts.extensions

import android.accounts.AccountManager
import android.content.Context
import android.content.pm.PackageManager
import android.provider.ContactsContract.RawContacts
import org.fossify.commons.extensions.getIntValue
import org.fossify.commons.extensions.getStringValueOrNull
import org.fossify.commons.extensions.queryCursor
import org.fossify.commons.helpers.SMT_PRIVATE
import org.fossify.commons.models.contacts.Contact
import org.fossify.commons.models.contacts.ContactSource
import org.fossify.contacts.R

private const val GOOGLE_ACCOUNT_TYPE = "com.google"
private const val SAMSUNG_PHONE_ACCOUNT_TYPE = "vnd.sec.contact.phone"
private const val SAMSUNG_SIM_ACCOUNT_TYPE = "vnd.sec.contact.sim"
private const val SAMSUNG_SIM2_ACCOUNT_TYPE = "vnd.sec.contact.sim2"

/**
 * Returns the number of contacts per [ContactSource.getFullIdentifier]. [Contact.source] contains only the account
 * name, which can be shared by multiple accounts, so the account types have to be looked up.
 */
fun Context.getContactCountsBySource(contacts: List<Contact>): Map<String, Int> {
    val identifiers = getRawContactSourceIdentifiers()
    return contacts
        .groupingBy { if (it.isPrivate()) SMT_PRIVATE else identifiers[it.id].orEmpty() }
        .eachCount()
}

/**
 * Returns the [ContactSource.getFullIdentifier] of the account [contact] is stored in.
 */
fun Context.getContactSourceIdentifier(contact: Contact): String {
    return if (contact.isPrivate()) SMT_PRIVATE else getRawContactSourceIdentifiers()[contact.id].orEmpty()
}

/**
 * Returns the account that should be preselected for new contacts: the default one if it is set and still available,
 * otherwise the last used one.
 */
fun Context.getNewContactSource(contactSources: List<ContactSource>): ContactSource? {
    // the identifier is missing if the account was last used in an older app version, only its name is known then
    val contactCounts by lazy { getRawContactSourceIdentifiers().values.groupingBy { it }.eachCount() }
    return contactSources.firstOrNull { it.getFullIdentifier() == config.defaultContactSource }
        ?: contactSources.firstOrNull { it.getFullIdentifier() == config.lastUsedContactSourceIdentifier }
        ?: contactSources
            .filter { it.name == config.lastUsedContactSource }
            .maxByOrNull { contactCounts[it.getFullIdentifier()] ?: 0 }
        ?: contactSources.firstOrNull()
}

/**
 * Returns the user visible names of [contactSources] by [ContactSource.getFullIdentifier], for example "Google". The
 * account name is added on a second line only if there are multiple accounts of the same kind.
 */
fun Context.getContactSourceTitles(contactSources: List<ContactSource>): Map<String, String> {
    val labels = getAccountTypeLabels(contactSources)
    val labelCounts = contactSources.mapNotNull { labels[it.type] }.groupingBy { it }.eachCount()
    val titles = contactSources.associateWith {
        val label = labels[it.type]
        when {
            label == null -> it.publicName.ifEmpty { getString(org.fossify.commons.R.string.phone_storage) }
            labelCounts.getValue(label) == 1 || it.publicName == label -> label
            else -> "$label\n${it.publicName}"
        }
    }

    val titleCounts = titles.values.groupingBy { it }.eachCount()
    return titles.entries.associate { (source, title) ->
        val needsType = titleCounts.getValue(title) > 1 && source.type.isNotEmpty()
        source.getFullIdentifier() to if (needsType) "$title (${source.type})" else title
    }
}

/**
 * Returns the user visible names of the account types used by [contactSources], for example "Google" for "com.google".
 * Other apps can use the same name for their account type, they are listed by their app name.
 */
private fun Context.getAccountTypeLabels(contactSources: List<ContactSource>): Map<String, String> {
    val types = contactSources.map { it.type }.toSet()
    val authenticators = AccountManager.get(this).authenticatorTypes.filter { it.type in types }
    val appNames = authenticators.associate { it.type to (getAppName(it.packageName) ?: it.type) }
    val labels = authenticators.associate {
        val label = packageManager.getText(it.packageName, it.labelId, null)?.toString()
        it.type to if (label.isNullOrBlank() || label == it.type) appNames.getValue(it.type) else label
    }

    val labelCounts = labels.values.groupingBy { it }.eachCount()
    val uniqueLabels = labels.mapValues { (type, label) ->
        if (labelCounts.getValue(label) > 1 && type != GOOGLE_ACCOUNT_TYPE) appNames.getValue(type) else label
    }

    // Samsung devices store these contacts in accounts without an app
    return uniqueLabels + mapOf(
        SAMSUNG_PHONE_ACCOUNT_TYPE to getString(org.fossify.commons.R.string.phone_storage),
        SAMSUNG_SIM_ACCOUNT_TYPE to getString(R.string.sim_card, 1),
        SAMSUNG_SIM2_ACCOUNT_TYPE to getString(R.string.sim_card, 2)
    )
}

private fun Context.getRawContactSourceIdentifiers(): Map<Int, String> {
    val identifiers = HashMap<Int, String>()
    val projection = arrayOf(RawContacts._ID, RawContacts.ACCOUNT_NAME, RawContacts.ACCOUNT_TYPE)
    queryCursor(RawContacts.CONTENT_URI, projection, "${RawContacts.DELETED} = 0") { cursor ->
        val name = cursor.getStringValueOrNull(RawContacts.ACCOUNT_NAME).orEmpty()
        val type = cursor.getStringValueOrNull(RawContacts.ACCOUNT_TYPE).orEmpty()
        identifiers[cursor.getIntValue(RawContacts._ID)] = ContactSource(name, type, name).getFullIdentifier()
    }

    return identifiers
}

private fun Context.getAppName(packageName: String): String? {
    return try {
        packageManager.getApplicationLabel(packageManager.getApplicationInfo(packageName, 0)).toString()
    } catch (_: PackageManager.NameNotFoundException) {
        null
    }
}
