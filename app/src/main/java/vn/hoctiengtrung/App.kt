package vn.hoctiengtrung

import android.app.Application
import android.content.Context
import vn.hoctiengtrung.data.Backup
import vn.hoctiengtrung.data.Repository
import vn.hoctiengtrung.data.SettingsRepository
import vn.hoctiengtrung.data.content.ContentDatabase
import vn.hoctiengtrung.data.user.UserDatabase
import vn.hoctiengtrung.tts.Speaker

/** Nơi tạo và giữ các đối tượng dùng chung (DI thủ công, gọn và nhanh). */
class AppContainer(context: Context) {
    val settings = SettingsRepository(context)
    private val contentDb by lazy { ContentDatabase.create(context) }
    private val userDb by lazy { UserDatabase.create(context) }
    val repository by lazy { Repository(contentDb, userDb, settings) }
    val backup by lazy { Backup(userDb.dao()) }
    val speaker by lazy { Speaker(context) { contentDb.dao().audioAll() } }
}

class App : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
