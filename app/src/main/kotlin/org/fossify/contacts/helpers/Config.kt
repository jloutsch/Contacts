package org.fossify.contacts.helpers

import android.content.Context
import org.fossify.commons.helpers.BaseConfig
import org.fossify.commons.helpers.SHOW_TABS

class Config(context: Context) : BaseConfig(context) {
    companion object {
        fun newInstance(context: Context) = Config(context)
    }

    var showTabs: Int
        get() = prefs.getInt(SHOW_TABS, ALL_TABS_MASK)
        set(showTabs) = prefs.edit().putInt(SHOW_TABS, showTabs).apply()

    var autoBackupContactSources: Set<String>
        get() = prefs.getStringSet(AUTO_BACKUP_CONTACT_SOURCES, setOf())!!
        set(autoBackupContactSources) = prefs.edit().remove(AUTO_BACKUP_CONTACT_SOURCES).putStringSet(AUTO_BACKUP_CONTACT_SOURCES, autoBackupContactSources)
            .apply()

    // full identifier of the account selected for new contacts, empty if the last used one should be used
    var defaultContactSource: String
        get() = prefs.getString(DEFAULT_CONTACT_SOURCE, "")!!
        set(defaultContactSource) = prefs.edit().putString(DEFAULT_CONTACT_SOURCE, defaultContactSource).apply()

    // lastUsedContactSource contains only the account name, which can be shared by multiple accounts
    var lastUsedContactSourceIdentifier: String
        get() = prefs.getString(LAST_USED_CONTACT_SOURCE_IDENTIFIER, "")!!
        set(identifier) = prefs.edit().putString(LAST_USED_CONTACT_SOURCE_IDENTIFIER, identifier).apply()
}
