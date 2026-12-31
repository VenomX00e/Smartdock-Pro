package cu.axel.smartdock.adapters

import android.content.Context
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.ImageView
import android.widget.TextView
import cu.axel.smartdock.R
import cu.axel.smartdock.models.AppTask
import cu.axel.smartdock.utils.ColorUtils
import cu.axel.smartdock.utils.IconPackUtils
import cu.axel.smartdock.utils.Utils

class AppTaskAdapter(
    private val context: Context,
    tasks: ArrayList<AppTask>,
    private val iconPackUtils: IconPackUtils? = null
) : ArrayAdapter<AppTask>(context, R.layout.context_menu_entry, tasks) {
    private val monochromeIconStyle: Boolean = iconPackUtils?.isMonochromeMode == true
    private val iconPadding: Int = Utils.dpToPx(context, 5)

    override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
        var convertView = convertView
        if (convertView == null) convertView = LayoutInflater.from(context).inflate(R.layout.context_menu_entry, null)
        val icon = convertView!!.findViewById<ImageView>(R.id.menu_entry_iv)
        val text = convertView.findViewById<TextView>(R.id.menu_entry_tv)
        val task = getItem(position)!!
        text.text = task.name
        val drawable = if (iconPackUtils != null) {
            if (monochromeIconStyle) {
                iconPackUtils.getMonochromeIcon(task.packageName, task.icon)
            } else {
                iconPackUtils.getAppThemedIcon(task.packageName) ?: task.icon
            }
        } else {
            task.icon
        }
        ColorUtils.applyIconStyle(
            icon,
            drawable,
            monochromeIconStyle,
            R.drawable.circle,
            iconPadding
        )
        return convertView
    }
}
