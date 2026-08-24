package com.foodexpress.controller.common;

import com.foodexpress.util.FxmlView;

/**
 * One entry in the sidebar.
 *
 * <p>The set of items a role sees is data, not code: {@link AppShellController} builds the
 * sidebar by walking a list of these.</p>
 *
 * @param glyph  small emoji shown before the label
 * @param label  text on the button
 * @param view   screen the button opens in the content area
 * @param title  heading shown in the top bar while this screen is open
 * @param subtitle short line under the heading
 */
public record NavItem(String glyph, String label, FxmlView view, String title, String subtitle) {

    public String buttonText() {
        return glyph + "   " + label;
    }
}
