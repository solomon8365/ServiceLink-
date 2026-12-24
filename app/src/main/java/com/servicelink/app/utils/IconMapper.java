package com.servicelink.app.utils;

import androidx.annotation.DrawableRes;

import com.servicelink.app.R;

import java.util.Locale;

/**
 * Maps backend category icon keys or names to local Material vector drawables as placeholders/fallbacks.
 */
public final class IconMapper {

    private IconMapper() {
    }

    @DrawableRes
    public static int resolveCategoryIcon(String iconKey, String categoryName) {
        String source = (iconKey != null && !iconKey.trim().isEmpty())
                ? iconKey.trim().toLowerCase(Locale.ROOT)
                : (categoryName != null ? categoryName.trim().toLowerCase(Locale.ROOT) : "");

        if (source.contains("plumb")) {
            return R.drawable.ic_cat_plumbing;
        } else if (source.contains("electr")) {
            return R.drawable.ic_cat_electrical;
        } else if (source.contains("clean")) {
            return R.drawable.ic_cat_cleaning;
        } else if (source.contains("paint")) {
            return R.drawable.ic_cat_painting;
        } else if (source.contains("carpen") || source.contains("wood")) {
            return R.drawable.ic_cat_carpentry;
        } else if (source.contains("transport") || source.contains("mov") || source.contains("deliv")) {
            return R.drawable.ic_cat_transport;
        } else if (source.contains("beauty") || source.contains("care") || source.contains("salon")) {
            return R.drawable.ic_cat_beauty;
        } else if (source.contains("comput") || source.contains("tech") || source.contains("it") || source.contains("repair")) {
            return R.drawable.ic_cat_computer;
        }
        return R.drawable.ic_category;
    }
}
