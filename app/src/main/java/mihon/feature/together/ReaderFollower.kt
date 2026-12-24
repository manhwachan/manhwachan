package mihon.feature.together

import android.os.SystemClock
import android.view.MotionEvent
import eu.kanade.tachiyomi.ui.reader.ReaderViewModel
import eu.kanade.tachiyomi.ui.reader.viewer.Viewer
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import tachiyomi.domain.manga.model.Manga

/** Connects a reader to [ReadTogether]: sends where this person scrolls and goes where the friend does. */
class ReaderFollower(
    private val readTogether: ReadTogether,
    private val viewModel: ReaderViewModel,
    private val onChapterMissing: () -> Unit,
) {
    // Whether the last to move was the person holding this device. Only then is the position sent, as sending back
    // where the friend went would have the two devices push each other around.
    private var isLeading = false
    private var isTouching = false
    private var lastInput = 0L

    private val viewer: Viewer?
        get() = viewModel.state.value.viewer

    fun onTouch(event: MotionEvent) {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> isTouching = true
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> isTouching = false
        }
        onInput()
    }

    fun onInput() {
        lastInput = SystemClock.uptimeMillis()
        if (readTogether.room.value == null) return
        isLeading = true
        viewer?.stopFollowing()
    }

    suspend fun run() {
        readTogether.room
            .map { room -> room != null && viewModel.manga?.let(room.manga::isFor) == true }
            .distinctUntilChanged()
            .collectLatest { isActive ->
                if (!isActive) return@collectLatest
                isLeading = false
                coroutineScope {
                    launch {
                        while (true) {
                            if (isLeading) position()?.let(readTogether::publish)
                            delay(SEND_INTERVAL)
                        }
                    }
                    readTogether.friendPosition.filterNotNull().collect(::follow)
                }
            }
    }

    fun position(): RoomPosition? {
        val (page, offset) = viewer?.getPosition() ?: return null
        return RoomPosition(page.chapter.chapter.url, page.index, offset)
    }

    private suspend fun follow(position: RoomPosition) {
        // The friend comes here instead
        if (isTouching || SystemClock.uptimeMillis() - lastInput < INPUT_PAUSE) return
        isLeading = false
        if (show(position)) return
        if (!viewModel.loadChapter(position.chapterUrl)) return onChapterMissing()
        // The pages get to the viewer a little after the chapter is loaded
        repeat(MAX_TRIES) {
            if (isLeading || show(position)) return
            delay(SEND_INTERVAL)
        }
    }

    private fun show(position: RoomPosition): Boolean {
        val chapters = viewModel.state.value.viewerChapters ?: return false
        val page = listOfNotNull(chapters.currChapter, chapters.nextChapter, chapters.prevChapter)
            .find { it.chapter.url == position.chapterUrl }
            ?.pages?.getOrNull(position.page)
            ?: return false
        return viewer?.follow(page, position.offset) == true
    }

    private companion object {
        const val SEND_INTERVAL = 200L
        const val INPUT_PAUSE = 800L
        const val MAX_TRIES = 25
    }
}

fun RoomManga.isFor(manga: Manga) = source == manga.source && url == manga.url
