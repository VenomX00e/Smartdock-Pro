package cu.axel.smartdock.fragments

import android.os.Bundle
import android.view.View
import androidx.preference.PreferenceFragmentCompat
import cu.axel.smartdock.R

class PreferencesFragment : PreferenceFragmentCompat() {
    override fun onCreatePreferences(arg0: Bundle?, arg1: String?) {
        setPreferencesFromResource(R.xml.preferences_main, arg1)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        setDivider(null)
        setDividerHeight(0)
        listView.apply {
            clipToPadding = false
            setPadding(0, 6, 0, 24)
            overScrollMode = View.OVER_SCROLL_NEVER
        }
    }
}