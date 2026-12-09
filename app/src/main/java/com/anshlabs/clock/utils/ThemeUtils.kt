/*
 * Copyright (C) 2016 The Android Open Source Project
 * modified
 * SPDX-License-Identifier: Apache-2.0 AND GPL-3.0-only
 */

package com.anshlabs.clock.utils

import android.annotation.SuppressLint
import android.app.Activity
import android.app.Application
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.content.res.Configuration.ORIENTATION_LANDSCAPE
import android.content.res.Configuration.ORIENTATION_PORTRAIT
import android.content.res.Resources
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.AnimatedStateListDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.os.Bundle
import android.util.DisplayMetrics
import android.view.ActionMode
import android.view.ContextThemeWrapper
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.view.WindowManager
import android.widget.GridView
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.TextView
import androidx.appcompat.content.res.AppCompatResources
import androidx.appcompat.view.menu.ActionMenuItemView
import androidx.appcompat.widget.ActionMenuView
import androidx.appcompat.widget.Toolbar
import androidx.core.app.ActivityOptionsCompat
import androidx.core.content.ContextCompat
import androidx.core.util.TypedValueCompat.dpToPx
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.recyclerview.widget.RecyclerView
import com.anshlabs.clock.R
import com.anshlabs.clock.data.SettingsDAO
import com.anshlabs.clock.settings.PreferencesDefaultValues.BLACK_ACCENT_COLOR
import com.anshlabs.clock.settings.PreferencesDefaultValues.BLUE_ACCENT_COLOR
import com.anshlabs.clock.settings.PreferencesDefaultValues.BLUE_GRAY_ACCENT_COLOR
import com.anshlabs.clock.settings.PreferencesDefaultValues.BROWN_ACCENT_COLOR
import com.anshlabs.clock.settings.PreferencesDefaultValues.GREEN_ACCENT_COLOR
import com.anshlabs.clock.settings.PreferencesDefaultValues.INDIGO_ACCENT_COLOR
import com.anshlabs.clock.settings.PreferencesDefaultValues.ORANGE_ACCENT_COLOR
import com.anshlabs.clock.settings.PreferencesDefaultValues.PINK_ACCENT_COLOR
import com.anshlabs.clock.settings.PreferencesDefaultValues.PURPLE_ACCENT_COLOR
import com.anshlabs.clock.settings.PreferencesDefaultValues.RED_ACCENT_COLOR
import com.anshlabs.clock.settings.PreferencesDefaultValues.YELLOW_ACCENT_COLOR
import com.anshlabs.clock.uicomponents.CustomTooltip
import com.google.android.material.color.MaterialColors
import java.io.File
import java.util.ArrayList
import java.util.HashMap

object ThemeUtils {

    private val fontCache = HashMap<String, Typeface>()
    private val textViewCache = HashMap<View, List<TextView>>()

    /**
     * Configure the activity to allow display in the cutout area (notch/front camera).
     *
     * @param window The activity window (via getWindow()).
     */
    @JvmStatic
    fun allowDisplayCutout(window: Window) {
        if (SdkUtils.isAtLeastAndroid9()) {
            val layoutParams = window.attributes
            layoutParams.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            window.attributes = layoutParams
        }
    }

    /**
     * Hides the system navigation and status bars for an immersive experience.
     */
    @JvmStatic
    fun hideSystemBars(window: Window, view: View) {
        val controller = WindowCompat.getInsetsController(window, view)
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
    }

    /** @return `true` if the device is in dark mode. `false` otherwise. */
    @JvmStatic
    fun isNight(res: Resources): Boolean {
        return res.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
    }

    /**
     * @return `true` if the device is currently in portrait or reverse portrait orientation.
     * `false` otherwise.
     */
    @JvmStatic
    fun isPortrait(): Boolean {
        return Resources.getSystem().configuration.orientation == ORIENTATION_PORTRAIT
    }

    /**
     * @return `true` if the given context's configuration is in portrait orientation.
     * `false` otherwise.
     */
    @JvmStatic
    fun isPortrait(context: Context): Boolean {
        return context.resources.configuration.orientation == ORIENTATION_PORTRAIT
    }

    /**
     * @return `true` if the device is currently in landscape or reverse landscape orientation.
     * `false` otherwise.
     */
    @JvmStatic
    fun isLandscape(): Boolean {
        return Resources.getSystem().configuration.orientation == ORIENTATION_LANDSCAPE
    }

    /**
     * @return `true` if the given context's configuration is in landscape orientation.
     * `false` otherwise.
     */
    @JvmStatic
    fun isLandscape(context: Context): Boolean {
        return context.resources.configuration.orientation == ORIENTATION_LANDSCAPE
    }

    /** @return `true` if the device is a tablet. `false` otherwise. */
    @JvmStatic
    fun isTablet(): Boolean {
        return Resources.getSystem().configuration.smallestScreenWidthDp >= 600
    }

    /** @return `true` if the current layout direction is RTL. `false` otherwise. */
    @JvmStatic
    fun isRTL(context: Context): Boolean {
        return context.resources.configuration.layoutDirection == View.LAYOUT_DIRECTION_RTL
    }

    /** @return `true` if the system animations are disabled. `false` otherwise. */
    @JvmStatic
    fun areSystemAnimationsDisabled(context: Context): Boolean {
        return android.provider.Settings.Global.getFloat(
            context.contentResolver,
            android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f
        ) == 0f
    }

    /**
     * Loads a [Typeface] from the given font file path.
     *
     * This method attempts to create a typeface from the specified file path.
     * If the path is null, the file does not exist, or the font cannot be loaded, the default system font will be used.
     *
     * @param fontPath the absolute path to the font file (.ttf or .otf), may be null
     * @return the loaded [Typeface], or `null` if loading fails
     */
    @JvmStatic
    fun loadFont(fontPath: String?): Typeface? {
        if (fontPath == null) {
            return null
        }

        if (fontCache.containsKey(fontPath)) {
            return fontCache[fontPath]
        }

        val file = File(fontPath)
        if (!file.exists() || !file.isFile) {
            LogUtils.w("Font file not found: $fontPath")
            return null
        }

        return try {
            val typeface = Typeface.createFromFile(file)
            fontCache[fontPath] = typeface
            typeface
        } catch (e: Exception) {
            LogUtils.e("Error loading font: $fontPath", e)
            null
        }
    }

    /**
     * Returns a bold [Typeface] based on the font located at the given path.
     *
     * If the font cannot be loaded or the path is null, a default bold sans-serif typeface is returned instead.
     *
     * @param fontPath the file path of the custom font to load, or null
     * @return a bold Typeface, either custom or default
     */
    @JvmStatic
    fun boldTypeface(fontPath: String?): Typeface {
        if (fontPath == null) {
            return Typeface.create("sans-serif", Typeface.BOLD)
        }

        val boldKey = "${fontPath}_BOLD"

        if (fontCache.containsKey(boldKey)) {
            return fontCache[boldKey]!!
        }

        val baseTypeface = loadFont(fontPath)

        if (baseTypeface == null) {
            return Typeface.create("sans-serif", Typeface.BOLD)
        }

        val boldTypeface = Typeface.create(baseTypeface, Typeface.BOLD)
        fontCache[boldKey] = boldTypeface

        return boldTypeface
    }

    @JvmStatic
    fun removeFontFromCache(fontPath: String?) {
        if (fontPath == null) {
            return
        }

        fontCache.remove(fontPath)
        fontCache.remove("${fontPath}_BOLD")
    }

    /**
     * Applies the specified [Typeface] to the given view and all of its child views recursively.
     *
     * If the view is a [TextView], its typeface is updated. If the view is a [ViewGroup],
     * the method iterates through all children and applies the typeface to each one.
     *
     * @param root the root view from which the typeface should be applied recursively
     * @param typeface the [Typeface] to apply
     */
    @JvmStatic
    fun applyTypeface(root: View, typeface: Typeface?) {
        if (typeface == null) {
            return
        }

        val labels = getCachedTextViews(root)

        for (tv in labels) {
            tv.typeface = typeface
        }
    }

    /**
     * Recursively collects all [TextView] instances contained within the given view.
     *
     * @param root the root view to search
     * @return a list of all TextViews found in the view hierarchy
     */
    @JvmStatic
    fun findAllTextViews(root: View): List<TextView> {
        val result = ArrayList<TextView>()
        if (root is TextView) {
            result.add(root)
        } else if (root is ViewGroup) {
            for (i in 0 until root.childCount) {
                result.addAll(findAllTextViews(root.getChildAt(i)))
            }
        }

        return result
    }

    /**
     * Returns all [TextView] contained within the given view, using a cached
     * lookup when available.
     *
     * If the view has not been processed before, its TextViews are discovered
     * recursively and stored for future reuse.
     *
     * @param itemView the root view to inspect
     * @return a cached or newly discovered list of TextViews
     */
    private fun getCachedTextViews(itemView: View): List<TextView> {
        val cached = textViewCache[itemView]
        if (cached != null) {
            return cached
        }

        val found = findAllTextViews(itemView)
        textViewCache[itemView] = found
        return found
    }

    /**
     * Recursively traverses the view tree and applies the specified typeface to all [TextView] instances found.
     *
     * @param view     The root view to start the traversal from (e.g., a BottomSheet or Layout).
     * @param typeface The typeface to apply.
     */
    @JvmStatic
    fun applyFontToTextViews(view: View?, typeface: Typeface?) {
        if (view == null || typeface == null) {
            return
        }

        if (view is TextView) {
            view.typeface = typeface
        } else if (view is RecyclerView) {
            view.addOnChildAttachStateChangeListener(object : RecyclerView.OnChildAttachStateChangeListener {
                override fun onChildViewAttachedToWindow(child: View) {
                    applyFontToTextViews(child, typeface)
                }

                override fun onChildViewDetachedFromWindow(child: View) {}
            })

            for (i in 0 until view.childCount) {
                applyFontToTextViews(view.getChildAt(i), typeface)
            }
        } else if (view is GridView) {
            view.setOnHierarchyChangeListener(object : ViewGroup.OnHierarchyChangeListener {
                override fun onChildViewAdded(parent: View, child: View) {
                    applyFontToTextViews(child, typeface)
                }

                override fun onChildViewRemoved(parent: View, child: View) {}
            })

            for (i in 0 until view.childCount) {
                applyFontToTextViews(view.getChildAt(i), typeface)
            }
        } else if (view is ViewGroup) {
            for (i in 0 until view.childCount) {
                applyFontToTextViews(view.getChildAt(i), typeface)
            }
        }
    }

    /**
     * Disables system autofill for a given TextView and removes the corresponding option from the context menu (Copy/Paste).
     */
    @JvmStatic
    fun disableAutofill(vararg textViews: TextView) {
        if (SdkUtils.isAtLeastAndroid8()) {
            val filterAutofillCallback: ActionMode.Callback = object : ActionMode.Callback {
                override fun onCreateActionMode(mode: ActionMode, menu: Menu): Boolean {
                    return true
                }

                override fun onPrepareActionMode(mode: ActionMode, menu: Menu): Boolean {
                    menu.removeItem(android.R.id.autofill)
                    return true
                }

                override fun onActionItemClicked(mode: ActionMode, item: MenuItem): Boolean {
                    return false
                }

                override fun onDestroyActionMode(mode: ActionMode) {
                }
            }

            for (textView in textViews) {
                textView.importantForAutofill = View.IMPORTANT_FOR_AUTOFILL_NO
                textView.customSelectionActionModeCallback = filterAutofillCallback
                textView.customInsertionActionModeCallback = filterAutofillCallback
            }
        }
    }

    /**
     * Returns the style resource corresponding to the user's selected accent color.
     *
     * If automatic night accent colors are enabled, the daytime accent is always used.
     * Otherwise, the method selects between the normal and night accent color depending
     * on whether the system is currently in night mode.
     *
     * @param context                       the context used to check night mode
     * @param isAutoNightAccentColorEnabled true if automatic night accent colors are enabled
     * @param accentColor                   the accent color selected for day mode
     * @param nightAccentColor              the accent color selected for night mode
     * @return the style resource ID matching the resolved accent color
     */
    @JvmStatic
    fun getAccentStyle(
        context: Context, isAutoNightAccentColorEnabled: Boolean, accentColor: String,
        nightAccentColor: String
    ): Int {
        val colorKey = if (isNight(context.resources) && !isAutoNightAccentColorEnabled) nightAccentColor else accentColor

        return when (colorKey) {
            BLACK_ACCENT_COLOR -> R.style.BlackAccentColor
            BLUE_ACCENT_COLOR -> R.style.BlueAccentColor
            BLUE_GRAY_ACCENT_COLOR -> R.style.BlueGrayAccentColor
            BROWN_ACCENT_COLOR -> R.style.BrownAccentColor
            GREEN_ACCENT_COLOR -> R.style.GreenAccentColor
            INDIGO_ACCENT_COLOR -> R.style.IndigoAccentColor
            ORANGE_ACCENT_COLOR -> R.style.OrangeAccentColor
            PINK_ACCENT_COLOR -> R.style.PinkAccentColor
            PURPLE_ACCENT_COLOR -> R.style.PurpleAccentColor
            RED_ACCENT_COLOR -> R.style.RedAccentColor
            YELLOW_ACCENT_COLOR -> R.style.YellowAccentColor
            else -> R.style.Theme_DeskClock
        }
    }

    /**
     * Retrieves the specific night mode background color associated with the given accent color.
     * If the theme is unrecognized, a default dark color is returned (adapting to Android 12+ if necessary).
     *
     * @param context     The context used to resolve the color resources.
     * @param accentColor The selected accent color identifier.
     * @return The resolved background color integer for night mode.
     */
    @JvmStatic
    fun getNightBackgroundColor(context: Context, accentColor: String): Int {
        return when (accentColor) {
            BLACK_ACCENT_COLOR -> ContextCompat.getColor(context, android.R.color.black)
            BLUE_ACCENT_COLOR -> ContextCompat.getColor(context, R.color.nightBlueColorBackground)
            BLUE_GRAY_ACCENT_COLOR -> ContextCompat.getColor(context, R.color.nightBlueGrayColorBackground)
            BROWN_ACCENT_COLOR -> ContextCompat.getColor(context, R.color.nightBrownColorBackground)
            GREEN_ACCENT_COLOR -> ContextCompat.getColor(context, R.color.nightGreenColorBackground)
            INDIGO_ACCENT_COLOR -> ContextCompat.getColor(context, R.color.nightIndigoColorBackground)
            ORANGE_ACCENT_COLOR -> ContextCompat.getColor(context, R.color.nightOrangeColorBackground)
            PINK_ACCENT_COLOR -> ContextCompat.getColor(context, R.color.nightPinkColorBackground)
            PURPLE_ACCENT_COLOR -> ContextCompat.getColor(context, R.color.nightPurpleColorBackground)
            RED_ACCENT_COLOR -> ContextCompat.getColor(context, R.color.nightRedColorBackground)
            YELLOW_ACCENT_COLOR -> ContextCompat.getColor(context, R.color.nightYellowColorBackground)
            else -> ContextCompat.getColor(
                context, if (SdkUtils.isAtLeastAndroid12())
                    android.R.color.system_neutral1_900
                else R.color.nightDefaultColorBackground
            )
        }
    }

    /**
     * Resolves the currently active accent color based on the current theme (day/night)
     * and user preferences for automatic night accent colors.
     *
     * @param context                       The context used to determine if night mode is active.
     * @param isAutoNightAccentColorEnabled `true` if automatic night mode accent colors are enabled; `false` otherwise.
     * @param nightAccentColor              The selected night accent color identifier.
     * @param accentColor                   The selected accent color identifier.
     * @return The resolved accent color string identifier.
     */
    @JvmStatic
    fun getActiveAccentColor(
        context: Context, isAutoNightAccentColorEnabled: Boolean,
        nightAccentColor: String, accentColor: String
    ): String {
        return if (isNight(context.resources) && !isAutoNightAccentColorEnabled) nightAccentColor else accentColor
    }

    /**
     * Creates a themed context applying the user's selected accent color style.
     *
     * This ensures that custom toasts correctly resolve Material color attributes
     * such as `colorSecondary`, even when called from non-UI contexts.
     *
     * @param context     the base context
     * @param accentStyle the style resource corresponding to the user's selected accent color
     * @return a ContextThemeWrapper applying the correct accent style
     */
    @JvmStatic
    fun getThemedContext(context: Context, accentStyle: Int): Context {
        var baseContext: Context = context

        if (context is Application) {
            baseContext = ContextThemeWrapper(context, R.style.Theme_DeskClock)
        }

        return ContextThemeWrapper(baseContext, accentStyle)
    }

    /**
     * Installs custom tooltips on all action menu items inside the given [Toolbar].
     *
     * This method disables the default system tooltips and replaces them with
     * custom tooltips displayed below each icon when long-pressed.
     *
     * @param toolbar        the Toolbar whose action items should receive custom tooltips
     * @param typeface       the [Typeface] applied to the text
     * @param displayMetrics the display metrics containing screen size and density
     */
    @JvmStatic
    fun applyToolbarTooltips(toolbar: Toolbar, typeface: Typeface?, displayMetrics: DisplayMetrics) {
        for (i in 0 until toolbar.childCount) {
            val child = toolbar.getChildAt(i)

            if (child is ActionMenuView) {
                for (j in 0 until child.childCount) {
                    val itemView = child.getChildAt(j)

                    // Disable the system tooltip
                    ViewCompat.setTooltipText(itemView, null)

                    // Install the tooltip custom
                    itemView.setOnLongClickListener { v ->
                        if (v is ActionMenuItemView) {
                            @SuppressLint("RestrictedApi")
                            val item = v.itemData
                            val title = item?.title
                            if (title != null) {
                                CustomTooltip.showBelow(v, typeface, displayMetrics, title.toString())
                            }
                        }
                        true
                    }
                }
            } else if (child is ImageButton) {
                val contentDesc: CharSequence? = child.contentDescription

                if (contentDesc != null) {
                    // Disable the system tooltip
                    ViewCompat.setTooltipText(child, null)

                    // Install the tooltip custom
                    child.setOnLongClickListener { v ->
                        CustomTooltip.showBelow(v, typeface, displayMetrics, contentDesc.toString())
                        true
                    }
                }
            }
        }
    }

    /**
     * Apply a Material Expressive background to a group of views.
     */
    @JvmStatic
    fun applyExpressiveBackgroundsToGroup(
        context: Context, displayMetrics: DisplayMetrics,
        isCardBackgroundDisplayed: Boolean, isCardBorderDisplayed: Boolean,
        isAmoledDarkMode: Boolean, vararg views: View
    ) {
        val visibleViews = ArrayList<View>()
        for (view in views) {
            if (view.visibility == View.VISIBLE) {
                visibleViews.add(view)
            }
        }

        val totalCount = visibleViews.size
        if (totalCount == 0) {
            return
        }

        var backgroundColor: Int? = null
        if (!isCardBackgroundDisplayed) {
            backgroundColor = MaterialColors.getColor(
                context, com.google.android.material.R.attr.colorSurfaceContainerLowest, Color.BLACK
            )
        }

        for (i in 0 until totalCount) {
            val view = visibleViews[i]

            val cardBackground = expressiveCardBackgroundWithColor(
                context, displayMetrics, isCardBackgroundDisplayed,
                isCardBorderDisplayed, isAmoledDarkMode, i, totalCount, backgroundColor
            )

            view.background = rippleDrawable(context, cardBackground)
        }
    }

    /** @return a Material card. */
    @JvmStatic
    fun cardBackground(
        context: Context, displayMetrics: DisplayMetrics,
        isCardBackgroundDisplayed: Boolean, isCardBorderDisplayed: Boolean, isAmoledDarkMode: Boolean
    ): Drawable {
        val gradientDrawable = GradientDrawable()
        val radius = dpToPx(18f, displayMetrics)

        gradientDrawable.cornerRadius = radius

        return applyCardStyle(
            context, displayMetrics, isCardBackgroundDisplayed, isCardBorderDisplayed, isAmoledDarkMode, gradientDrawable, null
        )
    }

    /** @return a Material Expressive card. */
    @JvmStatic
    fun expressiveCardBackground(
        context: Context, displayMetrics: DisplayMetrics,
        isCardBackgroundDisplayed: Boolean, isCardBorderDisplayed: Boolean,
        isAmoledDarkMode: Boolean, position: Int, totalCount: Int
    ): Drawable {
        return buildExpressiveCard(
            context, displayMetrics, isCardBackgroundDisplayed, isCardBorderDisplayed, isAmoledDarkMode, position,
            totalCount, false, null
        )
    }

    /** @return a Material Expressive card with a custom background color. */
    @JvmStatic
    fun expressiveCardBackgroundWithColor(
        context: Context, displayMetrics: DisplayMetrics,
        isCardBackgroundDisplayed: Boolean, isCardBorderDisplayed: Boolean,
        isAmoledDarkMode: Boolean, position: Int, totalCount: Int,
        color: Int?
    ): Drawable {
        return buildExpressiveCard(
            context, displayMetrics, isCardBackgroundDisplayed, isCardBorderDisplayed, isAmoledDarkMode, position,
            totalCount, false, color
        )
    }

    /** @return a Material Expressive card for the landscape mode. */
    @JvmStatic
    fun expressiveCardBackgroundForLandscape(
        context: Context, displayMetrics: DisplayMetrics,
        isCardBackgroundDisplayed: Boolean, isCardBorderDisplayed: Boolean,
        isAmoledDarkMode: Boolean, position: Int, totalCount: Int
    ): Drawable {
        return buildExpressiveCard(
            context, displayMetrics, isCardBackgroundDisplayed, isCardBorderDisplayed, isAmoledDarkMode, position,
            totalCount, true, null
        )
    }

    /**
     * Convenience method for creating a Material Expressive card.
     */
    private fun buildExpressiveCard(
        context: Context, displayMetrics: DisplayMetrics,
        isCardBackgroundDisplayed: Boolean, isCardBorderDisplayed: Boolean, isAmoledDarkMode: Boolean,
        position: Int, totalCount: Int, isHorizontal: Boolean, color: Int?
    ): Drawable {
        val largeRadius = dpToPx(18f, displayMetrics)
        val smallRadius = dpToPx(4f, displayMetrics)
        val gradientDrawable = GradientDrawable()

        if (totalCount <= 1) {
            gradientDrawable.cornerRadius = largeRadius
        } else if (position == 0) {
            // First horizontal item
            if (isHorizontal) {
                if (isRTL(context)) {
                    // RTL : rounded on the right, square on the left
                    gradientDrawable.cornerRadii = floatArrayOf(
                        smallRadius, smallRadius, largeRadius, largeRadius,
                        largeRadius, largeRadius, smallRadius, smallRadius
                    )
                } else {
                    // LTR : rounded on the left, square on the right
                    gradientDrawable.cornerRadii = floatArrayOf(
                        largeRadius, largeRadius, smallRadius, smallRadius,
                        smallRadius, smallRadius, largeRadius, largeRadius
                    )
                }
            } else {
                // First vertical item: rounded at the top, square at the bottom
                gradientDrawable.cornerRadii = floatArrayOf(
                    largeRadius, largeRadius, largeRadius, largeRadius,
                    smallRadius, smallRadius, smallRadius, smallRadius
                )
            }
        } else if (position == totalCount - 1) {
            // Last horizontal item
            if (isHorizontal) {
                if (isRTL(context)) {
                    // RTL : square on the right, rounded on the left
                    gradientDrawable.cornerRadii = floatArrayOf(
                        largeRadius, largeRadius, smallRadius, smallRadius,
                        smallRadius, smallRadius, largeRadius, largeRadius
                    )
                } else {
                    // LTR : square on the left, rounded on the right
                    gradientDrawable.cornerRadii = floatArrayOf(
                        smallRadius, smallRadius, largeRadius, largeRadius,
                        largeRadius, largeRadius, smallRadius, smallRadius
                    )
                }
            } else {
                // Last vertical item: square at the top, rounded at the bottom
                gradientDrawable.cornerRadii = floatArrayOf(
                    smallRadius, smallRadius, smallRadius, smallRadius,
                    largeRadius, largeRadius, largeRadius, largeRadius
                )
            }
        } else {
            // Middle item: completely square
            gradientDrawable.cornerRadius = smallRadius
        }

        return applyCardStyle(
            context, displayMetrics, isCardBackgroundDisplayed, isCardBorderDisplayed, isAmoledDarkMode, gradientDrawable, color
        )
    }

    /**
     * Convenience methode for applying a background color and border to a drawable
     * according to user preferences.
     */
    private fun applyCardStyle(
        context: Context, displayMetrics: DisplayMetrics,
        isCardBackgroundDisplayed: Boolean, isCardBorderDisplayed: Boolean, isAmoledDarkMode: Boolean,
        drawable: GradientDrawable, color: Int?
    ): Drawable {
        if (color != null) {
            drawable.setColor(color)
        } else if (isCardBackgroundDisplayed) {
            drawable.setColor(MaterialColors.getColor(context, com.google.android.material.R.attr.colorSurface, Color.BLACK))
        } else {
            if (isNight(context.resources) && isAmoledDarkMode) {
                drawable.setColor(Color.BLACK)
            } else {
                drawable.setColor(MaterialColors.getColor(context, android.R.attr.colorBackground, Color.BLACK))
            }
        }

        if (isCardBorderDisplayed) {
            drawable.shape = GradientDrawable.RECTANGLE
            drawable.setStroke(
                dpToPx(2f, displayMetrics).toInt(), MaterialColors.getColor(
                    context, androidx.appcompat.R.attr.colorPrimary, Color.BLACK
                )
            )
        }

        return drawable
    }

    /**
     * Convenience method for creating circle drawable.
     */
    @JvmStatic
    fun circleDrawable(): Drawable {
        val gradientDrawable = GradientDrawable()
        gradientDrawable.shape = GradientDrawable.OVAL

        return gradientDrawable
    }

    /**
     * Convenience method for creating pill background.
     */
    @JvmStatic
    fun pillBackground(displayMetrics: DisplayMetrics, color: Int): Drawable {
        val radius = dpToPx(50f, displayMetrics).toInt()
        val drawable = GradientDrawable()

        drawable.cornerRadius = radius.toFloat()
        drawable.setColor(color)

        return drawable
    }

    /**
     * Convenience method for creating pill background.
     */
    @JvmStatic
    fun pillBackgroundFromAttr(context: Context, displayMetrics: DisplayMetrics, colorAttributeResId: Int): Drawable {
        val color = MaterialColors.getColor(context, colorAttributeResId, Color.BLACK)
        return pillBackground(displayMetrics, color)
    }

    /**
     * Convenience method to create ripple drawable.
     */
    @JvmStatic
    fun rippleDrawable(context: Context, displayMetrics: DisplayMetrics, color: Int): RippleDrawable {
        val gradientDrawable = GradientDrawable()
        gradientDrawable.cornerRadius = dpToPx(18f, displayMetrics)
        gradientDrawable.setColor(color)

        return rippleDrawable(context, gradientDrawable)
    }

    /**
     * Convenience method to create ripple drawable.
     */
    @JvmStatic
    fun rippleDrawable(context: Context, background: Drawable): RippleDrawable {
        val rippleColor = AppCompatResources.getColorStateList(context, R.color.ripple_color_primary)

        return RippleDrawable(rippleColor, background, null)
    }

    /**
     * Convenience method to create a pill-shaped ripple drawable using the default system ripple color.
     * A mask is automatically applied if the background color is transparent.
     */
    @JvmStatic
    fun pillRippleDrawable(context: Context, displayMetrics: DisplayMetrics, backgroundColor: Int): RippleDrawable {
        val background = pillBackground(displayMetrics, backgroundColor)
        val mask: Drawable? = if (backgroundColor == Color.TRANSPARENT) pillBackground(displayMetrics, Color.BLACK) else null

        val rippleColor = MaterialColors.getColor(context, androidx.appcompat.R.attr.colorControlHighlight, Color.BLACK)

        return RippleDrawable(ColorStateList.valueOf(rippleColor), background, mask)
    }

    /**
     * Calculate the amount by which the radius of a CircleTimerView should be offset by any
     * of the extra painted objects.
     */
    @JvmStatic
    fun calculateRadiusOffset(strokeSize: Float, dotStrokeSize: Float, markerStrokeSize: Float): Float {
        return maxOf(strokeSize, maxOf(dotStrokeSize, markerStrokeSize))
    }

    /**
     * Updates the enabled state and image tint of a slider-related [ImageView] button
     * (e.g. minus or plus) based on a given enabled flag.
     *
     * @param button  The ImageView button to update.
     * @param enabled Whether the button should be enabled.
     */
    @JvmStatic
    fun updateSliderButtonEnabledState(context: Context, button: ImageView, enabled: Boolean) {
        button.isEnabled = enabled

        if (enabled) {
            button.imageTintList = null
        } else {
            button.imageTintList = ColorStateList.valueOf(ContextCompat.getColor(context, R.color.colorDisabled))
        }
    }

    /**
     * Applies dynamic padding to a RecyclerView to prevent its content from being obscured
     * by the Floating Action Button (FAB).
     *
     * The padding is applied to the bottom in portrait mode or on tablets, and to the side
     * (respecting RTL/LTR layouts) for phones in landscape mode.
     *
     * @param context        The context used to determine the layout direction (RTL or LTR).
     * @param recyclerView   The target [RecyclerView] to apply the padding to.
     * @param totalPaddingPx The padding to apply to the [RecyclerView]
     */
    @JvmStatic
    fun applyFabPaddingToRecyclerView(context: Context, recyclerView: RecyclerView, totalPaddingPx: Int) {
        var paddingLeft = recyclerView.paddingLeft
        val paddingTop = recyclerView.paddingTop
        var paddingRight = recyclerView.paddingRight
        var paddingBottom = recyclerView.paddingBottom

        val isLandscapePhone = !isPortrait(context) && !isTablet()

        if (isLandscapePhone) {
            if (isRTL(context)) {
                paddingLeft = totalPaddingPx
            } else {
                paddingRight = totalPaddingPx
            }
        } else {
            paddingBottom = totalPaddingPx
        }

        recyclerView.clipToPadding = false
        recyclerView.setPadding(paddingLeft, paddingTop, paddingRight, paddingBottom)
    }

    /**
     * Calculates the total clearance space in pixels required to safely bypass the
     * Floating Action Button (FAB) without overlap.
     *
     * This calculation accounts for the largest configured FAB size, the FAB's native
     * margin from the screen edge, and a standard visual spacing gap.
     *
     * @param prefs          The SharedPreferences used to retrieve the configured FAB sizes.
     * @param displayMetrics The display metrics containing screen size and density.
     * @return The total required clearance margin in pixels.
     */
    @JvmStatic
    fun getFabClearanceMarginPx(prefs: SharedPreferences, displayMetrics: DisplayMetrics): Int {
        val centralFabSize = SettingsDAO.getCentralFabSize(prefs)
        val sideFabSize = SettingsDAO.getSideFabSize(prefs)
        val maxFabSizeDp = maxOf(centralFabSize, sideFabSize)

        val fabSizePx = dpToPx(maxFabSizeDp.toFloat(), displayMetrics).toInt()
        val distanceToFabPx = dpToPx(10f, displayMetrics).toInt()
        // Identical to the marginBottom of the FAB in the DeskClock.xml layout
        val fabScreenMarginPx = dpToPx(10f, displayMetrics).toInt()

        return fabSizePx + fabScreenMarginPx + distanceToFabPx
    }

    /**
     * Cancels any ongoing animations in the button drawable of all [RadioButton]s
     * within the given [RadioGroup].
     *
     * On some devices or Android versions, transitioning from the checked to unchecked state
     * can produce visual glitches (e.g., flickering).
     *
     * This method ensures that all RadioButtons immediately jump to their current drawable state
     * without any intermediate animation, preventing such artifacts.
     *
     * @param group The [RadioGroup] containing the [RadioButton]s to update.
     */
    @JvmStatic
    fun cancelRadioButtonDrawableAnimations(group: RadioGroup) {
        for (i in 0 until group.childCount) {
            val child = group.getChildAt(i)
            if (child is RadioButton) {
                val buttonDrawable = child.buttonDrawable
                if (buttonDrawable is AnimatedStateListDrawable) {
                    buttonDrawable.jumpToCurrentState()
                }
            }
        }
    }

    /**
     * Applies the appropriate enter transition (Fade or Slide) when creating an activity.
     * Should be called in onCreate() before super.onCreate().
     *
     * @param activity         The [Activity] being created
     * @param isFadeTransition `true` if the enter transition is a fade effect; a slide effect otherwise
     */
    @Suppress("DEPRECATION")
    @JvmStatic
    fun setActivityEnterTransition(activity: Activity, isFadeTransition: Boolean) {
        val enterAnim = if (isFadeTransition) R.anim.fade_in else R.anim.activity_slide_from_right
        val exitAnim = if (isFadeTransition) R.anim.fade_out else R.anim.activity_slide_to_left

        if (SdkUtils.isAtLeastAndroid14()) {
            activity.overrideActivityTransition(Activity.OVERRIDE_TRANSITION_OPEN, enterAnim, exitAnim)
        } else {
            @Suppress("DEPRECATION")
            activity.overridePendingTransition(enterAnim, exitAnim)
        }
    }

    /**
     * Starts an activity with the appropriate transition (Fade or Slide).
     *
     * @param context          The calling [Activity] or fragment
     * @param intent           The intent of the activity to start
     * @param isFadeTransition `true` if the transition is a fade effect; a slide effect otherwise
     */
    @JvmStatic
    fun startActivityWithTransition(context: Context, intent: Intent, isFadeTransition: Boolean) {
        val enterAnim = if (isFadeTransition) R.anim.fade_in else R.anim.activity_slide_from_right
        val exitAnim = if (isFadeTransition) R.anim.fade_out else R.anim.activity_slide_to_left

        val options = ActivityOptionsCompat.makeCustomAnimation(context, enterAnim, exitAnim).toBundle()

        context.startActivity(intent, options)
    }

    /**
     * Finishes an activity with the appropriate return transition (Fade or Slide).
     *
     * @param activity         The [Activity] to finish
     * @param isFadeTransition `true` if the transition is a fade effect; a slide effect otherwise
     */
    @Suppress("DEPRECATION")
    @JvmStatic
    fun finishActivityWithTransition(activity: Activity, isFadeTransition: Boolean) {
        activity.finish()

        val enterAnim = if (isFadeTransition) R.anim.fade_in else R.anim.activity_slide_from_left
        val exitAnim = if (isFadeTransition) R.anim.fade_out else R.anim.activity_slide_to_right

        if (SdkUtils.isAtLeastAndroid14()) {
            activity.overrideActivityTransition(Activity.OVERRIDE_TRANSITION_CLOSE, enterAnim, exitAnim)
        } else {
            @Suppress("DEPRECATION")
            activity.overridePendingTransition(enterAnim, exitAnim)
        }
    }
}
