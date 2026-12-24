package mihon.feature.recap

import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import eu.kanade.tachiyomi.data.saver.Image
import eu.kanade.tachiyomi.data.saver.ImageSaver
import eu.kanade.tachiyomi.data.saver.Location
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import mihon.feature.sync.cloud.CloudConfig
import tachiyomi.domain.history.repository.HistoryRepository
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlin.time.toKotlinInstant

@Immutable
data class RecapState(val period: RecapPeriod, val recap: ReadingRecap?, val hasTwins: Boolean)

@Inject
@ViewModelKey
@ContributesIntoMap(AppScope::class)
class RecapViewModel(
    private val historyRepository: HistoryRepository,
    private val imageSaver: ImageSaver,
    private val config: CloudConfig,
) : ViewModel() {

    private val mutableState = MutableStateFlow<RecapState?>(null)
    val state = mutableState.asStateFlow()

    fun open(period: RecapPeriod) {
        viewModelScope.launch(Dispatchers.Default) {
            val zone = ZoneId.systemDefault()
            val since = ZonedDateTime.now(zone).minusMonths(period.months).toInstant().toKotlinInstant()
            val read = historyRepository.getReadSince(since)
            val recap = readingRecap(read, zone, byWeek = period == RecapPeriod.MONTH)
            mutableState.value = RecapState(period, recap, hasTwins = config.isConfigured)
        }
    }

    fun close() {
        mutableState.value = null
    }

    suspend fun saveCard(card: Bitmap): Uri = withContext(Dispatchers.IO) {
        // What's drawn on the graphics card can't be read directly
        val bitmap = card.copy(Bitmap.Config.ARGB_8888, false)
        imageSaver.save(Image.Cover(bitmap, "reading-recap", Location.Cache))
    }
}
