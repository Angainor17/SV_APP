package com.github.axet.bookreader.widgets

import android.app.Activity
import android.app.Application
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.view.Gravity
import android.view.View
import android.view.Window
import android.widget.RelativeLayout
import androidx.appcompat.widget.PopupMenu
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.github.axet.androidlibrary.net.HttpClient
import com.github.axet.androidlibrary.preferences.AboutPreferenceCompat
import com.github.axet.bookreader.R
import com.github.axet.bookreader.app.Bookmark
import com.github.axet.bookreader.app.Bookmarks
import com.github.axet.bookreader.app.Storage
import com.github.axet.bookreader.services.ImagesProvider
import com.google.android.material.snackbar.Snackbar
import org.geometerplus.android.fbreader.dict.DictionaryUtil
import org.geometerplus.android.util.UIMessageUtil
import org.geometerplus.fbreader.bookmodel.BookModel
import org.geometerplus.fbreader.bookmodel.FBHyperlinkType
import org.geometerplus.fbreader.fbreader.ActionCode
import org.geometerplus.fbreader.fbreader.FBAction
import org.geometerplus.fbreader.fbreader.options.MiscOptions
import org.geometerplus.zlibrary.core.resources.ZLResource
import org.geometerplus.zlibrary.core.view.ZLPaintContext
import org.geometerplus.zlibrary.text.view.ZLTextHyperlinkRegionSoul
import org.geometerplus.zlibrary.text.view.ZLTextImageRegionSoul
import org.geometerplus.zlibrary.text.view.ZLTextViewBase
import org.geometerplus.zlibrary.text.view.ZLTextWordRegionSoul
import su.sv.managers.OnBookPagerManager

internal fun FBReaderView.registerActions(a: Activity, onBookPagerManager: OnBookPagerManager) {
    app.addAction(ActionCode.DISPLAY_BOOK_POPUP, object : FBAction(app) {
        override fun run(vararg params: Any?) {
        }
    })
    app.addAction(ActionCode.PROCESS_HYPERLINK, object : FBAction(app) {
        override fun run(vararg params: Any?) {
            if (pluginview != null) {
                val l = params[0] as BookModel.Label
                showHyperlink(l)
                return
            }
            val region = app.bookTextView.outlinedRegion
            if (region == null) {
                return
            }
            val soul = region.soul
            if (soul is ZLTextHyperlinkRegionSoul) {
                app.bookTextView.hideOutline()
                val hyperlink = soul.Hyperlink
                when (hyperlink.Type) {
                    FBHyperlinkType.EXTERNAL ->
                        AboutPreferenceCompat.openUrlDialog(context, hyperlink.Id)
                    FBHyperlinkType.INTERNAL, FBHyperlinkType.FOOTNOTE -> {
                        val hyperlinkId = checkNotNull(hyperlink.Id) { "Hyperlink without id" }
                        val snippet = app.getFootnoteData(hyperlinkId)
                        if (snippet != null) {
                            app.Collection.markHyperlinkAsVisited(checkNotNull(app.currentBook) { "No current book" }, hyperlinkId)
                            val showToast = when (app.miscOptions.showFootnoteToast.getValue()) {
                                MiscOptions.FootnoteToastEnum.never -> false
                                MiscOptions.FootnoteToastEnum.footnotesOnly -> hyperlink.Type == FBHyperlinkType.FOOTNOTE
                                MiscOptions.FootnoteToastEnum.footnotesAndSuperscripts ->
                                    hyperlink.Type == FBHyperlinkType.FOOTNOTE || region.isVerticallyAligned()
                                else -> true
                            }
                            if (showToast) {
                                app.bookTextView.outlineRegion(region)
                                val rootView = findViewById<View>(android.R.id.content)
                                if (rootView != null) {
                                    if (snippet.isEndOfText) {
                                        Snackbar.make(rootView, snippet.getText(), Snackbar.LENGTH_SHORT).show()
                                    } else {
                                        Snackbar.make(rootView, snippet.getText(), Snackbar.LENGTH_LONG)
                                            .setAction(ZLResource.resource("toast").getResource("more").getValue()) {
                                                app.bookTextView.hideOutline()
                                                showHyperlink(hyperlink)
                                            }
                                            .addCallback(object : Snackbar.Callback() {
                                                override fun onDismissed(transientBottomBar: Snackbar, event: Int) {
                                                    app.bookTextView.hideOutline()
                                                }
                                            })
                                            .show()
                                    }
                                }
                            } else {
                                requireInfo().position = position
                                showHyperlink(hyperlink)
                            }
                        }
                    }
                    else -> {}
                }
            } else if (soul is ZLTextImageRegionSoul) {
                val image = soul
                val anchor = View(context)
                val lp = RelativeLayout.LayoutParams(region.right - region.left, region.bottom - region.top)
                lp.leftMargin = region.left
                lp.topMargin = region.top
                if (widget is ScrollWidget) {
                    val p = checkNotNull((widget as ScrollWidget).findRegionView(soul)) { "Region view not found" }
                    lp.leftMargin += p.left
                    lp.topMargin += p.top
                }
                this@registerActions.addView(anchor, lp)
                val menu = PopupMenu(context, anchor, Gravity.BOTTOM)
                menu.inflate(R.menu.image_menu)
                menu.setOnMenuItemClickListener { item ->
                    val id = item.itemId
                    when (id) {
                        R.id.action_open -> {
                            val name = image.ImageElement.Id
                            val uri = Uri.parse(image.ImageElement.URL)
                            val intent = ImagesProvider.getProvider().openIntent(uri, name)
                            context.startActivity(intent)
                        }
                        R.id.action_share -> {
                            val name = image.ImageElement.Id
                            val type = Storage.getTypeByExt(ImagesProvider.EXT)
                            val uri = Uri.parse(image.ImageElement.URL)
                            val intent = ImagesProvider.getProvider().shareIntent(uri, name, type, Storage.getTitle(requireInfo()) + " (" + name + ")")
                            context.startActivity(intent)
                        }
                        R.id.action_original -> {
                            (app.bookTextView as FBReaderView.CustomView).setScalingType(image.ImageElement, ZLPaintContext.ScalingType.OriginalSize)
                            resetCaches()
                        }
                        R.id.action_zoom -> {
                            (app.bookTextView as FBReaderView.CustomView).setScalingType(image.ImageElement, ZLPaintContext.ScalingType.FitMaximum)
                            resetCaches()
                        }
                        R.id.action_original_all -> {
                            requireInfo().scales.clear()
                            requireInfo().scale = ZLTextViewBase.ImageFitting.covers
                            config.setValue(app.imageOptions.fitToScreen, ZLTextViewBase.ImageFitting.covers)
                            resetCaches()
                        }
                        R.id.action_zoom_all -> {
                            requireInfo().scales.clear()
                            requireInfo().scale = ZLTextViewBase.ImageFitting.all
                            config.setValue(app.imageOptions.fitToScreen, ZLTextViewBase.ImageFitting.all)
                            resetCaches()
                        }
                    }
                    true
                }
                menu.setOnDismissListener {
                    app.bookTextView.hideOutline()
                    widget?.repaint()
                    this@registerActions.removeView(anchor)
                }
                this@registerActions.post { menu.show() }
            } else if (soul is ZLTextWordRegionSoul) {
                DictionaryUtil.openTextInDictionary(
                    a,
                    soul.Word.getString(),
                    true,
                    region.top,
                    region.bottom
                ) {
                }
            }
        }
    })
    app.addAction(ActionCode.SHOW_MENU, object : FBAction(app) {
        override fun run(vararg params: Any?) {
            // Toggle fullscreen mode - listener notification is inside toggleFullscreen()
            toggleFullscreen()
        }

        private fun toggleFullscreen(): Boolean {
            val win = w
            if (win != null) {
                val controller = WindowInsetsControllerCompat(win, win.decorView)

                val bgColor = checkNotNull(app.bookTextView.getBackgroundColor()) { "No background color" }.intValue()
                val bgColorWithAlpha = if ((bgColor and -0x1000000) == 0)
                    (0xFF shl 24) or bgColor
                else
                    bgColor
                win.decorView.setBackgroundColor(bgColorWithAlpha)

                if (isFullscreenMode) {
                    isFullscreenMode = false
                    listener?.onFullscreenToggle(false)
                    post {
                        controller.show(WindowInsetsCompat.Type.systemBars())
                        updateSelectionAfterFullscreenChange()
                    }
                    return false
                } else {
                    isFullscreenMode = true
                    listener?.onFullscreenToggle(true)
                    post {
                        controller.hide(WindowInsetsCompat.Type.systemBars())
                        controller.systemBarsBehavior =
                            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                        updateSelectionAfterFullscreenChange()
                    }
                    return true
                }
            }
            return false
        }
    })
    app.addAction(ActionCode.SHOW_NAVIGATION, object : FBAction(app) {
        override fun isVisible(): Boolean {
            if (pluginview != null)
                return true
            val textModel = app.bookTextView.model
            return textModel != null && textModel.getParagraphsNumber() != 0
        }

        override fun run(vararg params: Any?) {
            listener?.onNavigationRequest()
        }
    })
    app.addAction(ActionCode.SELECTION_SHOW_PANEL, object : FBAction(app) {
        override fun run(vararg params: Any?) {
            val view = app.textView
            listener?.onSelectionShow(view.selectionStartY, view.selectionEndY)
        }
    })
    app.addAction(ActionCode.SELECTION_HIDE_PANEL, object : FBAction(app) {
        override fun run(vararg params: Any?) {
            listener?.onSelectionHide()
        }
    })
    app.addAction(ActionCode.SELECTION_COPY_TO_CLIPBOARD, object : FBAction(app) {
        override fun run(vararg params: Any?) {
            val text: String
            val sel = selection
            if (sel != null) {
                text = checkNotNull(sel.selection.getText()) { "Selection has no text" }
            } else {
                val snippet = app.bookTextView.selectedSnippet
                if (snippet == null)
                    return
                text = snippet.getText()
            }

            app.bookTextView.clearSelection()
            selectionClose()

            val clipboard = context.getSystemService(Application.CLIPBOARD_SERVICE) as ClipboardManager
            clipboard.text = text
            UIMessageUtil.showMessageText(a, clipboard.text.toString())

            if (widget is ScrollWidget) {
                (widget as ScrollWidget).adapter.processInvalidate()
                (widget as ScrollWidget).adapter.processClear()
            }
        }
    })
    app.addAction(ActionCode.SELECTION_SHARE, object : FBAction(app) {
        override fun run(vararg params: Any?) {
            val text: String
            val sel = selection
            if (sel != null) {
                text = checkNotNull(sel.selection.getText()) { "Selection has no text" }
            } else {
                val snippet = app.bookTextView.selectedSnippet
                if (snippet == null)
                    return
                text = snippet.getText()
            }

            app.bookTextView.clearSelection()
            selectionClose()

            val intent = Intent(Intent.ACTION_SEND)
            intent.type = HttpClient.CONTENTTYPE_TEXT
            intent.putExtra(Intent.EXTRA_SUBJECT, Storage.getTitle(requireInfo()))
            intent.putExtra(Intent.EXTRA_TEXT, text)
            a.startActivity(Intent.createChooser(intent, null))

            if (widget is ScrollWidget) {
                this@registerActions.post {
                    (widget as ScrollWidget).adapter.processInvalidate()
                    (widget as ScrollWidget).adapter.processClear()
                }
            }
        }
    })
    app.addAction(ActionCode.SELECTION_BOOKMARK, object : FBAction(app) {
        override fun run(vararg params: Any?) {
            if (params.isNotEmpty()) {
                val bm = params[0] as Bookmark
                listener?.onEditBookmark(bm)
            } else {
                val info = requireInfo()
                val bookmarks = info.bookmarks ?: Bookmarks().also { info.bookmarks = it }
                val bm: Bookmark
                val sel = selection
                if (sel != null) {
                    val s = sel.selection
                    bm = Bookmark(
                        checkNotNull(s.getText()) { "Selection has no text" },
                        checkNotNull(s.getStart()) { "Selection has no start" },
                        checkNotNull(s.getEnd()) { "Selection has no end" }
                    )
                } else {
                    val snippet = checkNotNull(app.bookTextView.selectedSnippet) { "No selected snippet" }
                    bm = Bookmark(snippet.getText(), snippet.getStart(), snippet.getEnd())
                }

                app.bookTextView.clearSelection()
                selectionClose()

                bm.coverUrl = info.coverUrl
                bm.bookFileUri = info.bookFileUri

                val context = extractSentenceContext(bm)

                if (context != null) {
                    bm.sentenceBefore = context.first
                    bm.sentenceAfter = context.second
                }

                bookmarks.add(bm)
                bookmarksUpdate()
                listener?.onBookmarksUpdate()
            }
        }
    })
    app.addAction(ActionCode.SELECTION_CLEAR, object : FBAction(app) {
        override fun run(vararg params: Any?) {
            app.bookTextView.clearSelection()
            selectionClose()
            if (widget is ScrollWidget) {
                (widget as ScrollWidget).adapter.processInvalidate()
                (widget as ScrollWidget).adapter.processClear()
            }
        }
    })
    app.addAction(ActionCode.CLEAR_FIND_RESULTS, object : FBAction(app) {
        override fun run(vararg params: Any?) {
            listener?.onSearchClose()
            searchClose()
            app.bookTextView.clearFindResults()
            resetNewPosition()
        }
    })

    app.addAction(ActionCode.VOLUME_KEY_SCROLL_FORWARD, object : FBAction(app) {
        override fun run(vararg params: Any?) {
            scrollNextPage()
        }
    })
    app.addAction(ActionCode.VOLUME_KEY_SCROLL_BACK, object : FBAction(app) {
        override fun run(vararg params: Any?) {
            scrollPrevPage()
        }
    })
    app.addAction(ActionCode.ASK_QUESTION, object : FBAction(app) {
        override fun run(vararg params: Any?) {
            selectionSVAction(onBookPagerManager::askQuestion)
        }
    })
    app.addAction(ActionCode.TEL_ABOUT_MISSPELL, object : FBAction(app) {
        override fun run(vararg params: Any?) {
            selectionSVAction(onBookPagerManager::tellAboutMisspell)
        }
    })
}

internal fun FBReaderView.selectionSVAction(action: CustomAction) {
    val snippet = app.bookTextView.selectedSnippet

    val text: String
    val pageIndex: Int
    val sel = selection
    if (sel != null) {
        text = checkNotNull(sel.selection.getText()) { "Selection has no text" }
        pageIndex = checkNotNull(sel.selection.getStart()) { "Selection has no start" }.paragraphIndex
    } else {
        if (snippet == null)
            return
        text = snippet.getText()
        pageIndex = snippet.getStart().paragraphIndex
    }

    app.bookTextView.clearSelection()
    selectionClose()

    val title = book?.info?.title ?: ""
    val authors = book?.info?.authors ?: ""

    action.action(
        context,
        text,
        title,
        authors,
        pageIndex
    )
}

internal fun interface CustomAction {
    fun action(
        context: Context,
        selectionText: String,
        title: String?,
        author: String?,
        page: Int
    )
}

private fun FBReaderView.requireInfo() = checkNotNull(book?.info) { "Book info is not loaded" }
