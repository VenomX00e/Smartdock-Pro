package cu.axel.smartdock.preferences

import android.content.Context
import android.content.res.ColorStateList
import android.util.AttributeSet
import android.widget.ImageView
import androidx.core.content.ContextCompat
import androidx.core.widget.ImageViewCompat
import androidx.preference.Preference
import androidx.preference.PreferenceViewHolder
import cu.axel.smartdock.R

class PreferenceHeader(context: Context, attrs: AttributeSet?) : Preference(context, attrs) {
    init {
        layoutResource = R.layout.preference_header
    }

    override fun onBindViewHolder(holder: PreferenceViewHolder) {
        super.onBindViewHolder(holder)
        val iconBadge = holder.findViewById(R.id.preference_icon_badge) as ImageView
        iconBadge.setImageDrawable(icon)

        val (bgRes, fgRes) = badgeColorsForFragment(fragment)
        iconBadge.backgroundTintList = ColorStateList.valueOf(ContextCompat.getColor(context, bgRes))
        ImageViewCompat.setImageTintList(
            iconBadge,
            ColorStateList.valueOf(ContextCompat.getColor(context, fgRes))
        )
    }

    private fun badgeColorsForFragment(fragmentName: String?): Pair<Int, Int> {
        return when {
            fragmentName == null -> R.color.ubk_icon_gray_bg to R.color.ubk_icon_gray_fg
            fragmentName.contains("Appearance") -> R.color.ubk_icon_purple_bg to R.color.ubk_icon_purple_fg
            fragmentName.contains("AppMenu") -> R.color.ubk_icon_blue_bg to R.color.ubk_icon_blue_fg
            fragmentName.contains("Dock") -> R.color.ubk_icon_teal_bg to R.color.ubk_icon_teal_fg
            fragmentName.contains("Desktop") -> R.color.ubk_icon_blue_bg to R.color.ubk_icon_blue_fg
            fragmentName.contains("DefaultApps") -> R.color.ubk_icon_amber_bg to R.color.ubk_icon_amber_fg
            fragmentName.contains("Keyboard") -> R.color.ubk_icon_gray_bg to R.color.ubk_icon_gray_fg
            fragmentName.contains("HotCorners") -> R.color.ubk_icon_orange_bg to R.color.ubk_icon_orange_fg
            fragmentName.contains("Notification") -> R.color.ubk_icon_amber_bg to R.color.ubk_icon_amber_fg
            fragmentName.contains("Sounds") -> R.color.ubk_icon_teal_bg to R.color.ubk_icon_teal_fg
            fragmentName.contains("Advanced") -> R.color.ubk_icon_orange_bg to R.color.ubk_icon_orange_fg
            else -> R.color.ubk_icon_gray_bg to R.color.ubk_icon_gray_fg
        }
    }
}