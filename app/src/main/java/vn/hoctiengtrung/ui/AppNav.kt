package vn.hoctiengtrung.ui

import android.net.Uri
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Style
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import vn.hoctiengtrung.data.PathItem
import vn.hoctiengtrung.ui.components.LocalContainer
import vn.hoctiengtrung.ui.grammar.GrammarScreen
import vn.hoctiengtrung.ui.course.CourseScreen
import vn.hoctiengtrung.ui.course.LessonScreen
import vn.hoctiengtrung.ui.dict.DictScreen
import vn.hoctiengtrung.ui.dict.WordScreen
import vn.hoctiengtrung.ui.home.HomeScreen
import vn.hoctiengtrung.ui.home.OnboardingScreen
import vn.hoctiengtrung.ui.more.MoreScreen
import vn.hoctiengtrung.ui.mywords.AddWordScreen
import vn.hoctiengtrung.ui.mywords.MyWordsScreen
import vn.hoctiengtrung.ui.pinyin.PinyinScreen
import vn.hoctiengtrung.ui.reading.ReadingListScreen
import vn.hoctiengtrung.ui.reading.ReadingScreen
import vn.hoctiengtrung.reminder.levelName
import vn.hoctiengtrung.ui.quiz.QuizScreen
import vn.hoctiengtrung.ui.review.ReviewScreen
import vn.hoctiengtrung.ui.settings.SettingsScreen
import vn.hoctiengtrung.ui.stats.StatsScreen
import vn.hoctiengtrung.ui.writing.WritingScreen

object Routes {
    const val HOME = "home"
    const val COURSE = "course"
    const val REVIEW = "review"
    const val DICT = "dict"
    const val MORE = "more"
    const val ONBOARDING = "onboarding"
    const val LESSON = "lesson/{level}/{lesson}"
    const val WORD = "word/{hanzi}"
    const val WRITING = "writing/{text}"
    const val QUIZ = "quiz"
    const val PINYIN = "pinyin"
    const val MY_WORDS = "mywords"
    const val ADD_WORD = "addword?hanzi={hanzi}"
    const val STATS = "stats"
    const val SETTINGS = "settings"
    const val GRAMMAR = "grammar/{id}"
    const val READING = "reading/{id}"
    const val READINGS = "readings"
    const val SENTENCES = "sentences"
    const val EXAM = "exam"
    const val SPEAKING = "speaking"
    const val SENTENCE_WRITING = "sentencewriting"
    const val LEECHES = "leeches"

    fun lesson(level: Int, lesson: Int) = "lesson/$level/$lesson"
    fun grammar(id: Int) = "grammar/$id"
    fun reading(id: Int) = "reading/$id"
    fun item(item: PathItem) = when (item) {
        is PathItem.Vocab -> lesson(item.level, item.lesson)
        is PathItem.Grammar -> grammar(item.id)
        is PathItem.Reading -> reading(item.id)
    }

    /** Nhãn nút "Tiếp theo: …". */
    fun nextLabel(item: PathItem) = "Tiếp theo: " + when (item) {
        is PathItem.Vocab -> "${levelName(item.level)} · Bài ${item.lesson}"
        is PathItem.Grammar -> "Ngữ pháp · ${item.title}"
        is PathItem.Reading -> "Bài đọc · ${item.title}"
    }
    fun word(hanzi: String) = "word/${Uri.encode(hanzi)}"
    fun writing(text: String) = "writing/${Uri.encode(text)}"
    fun addWord(hanzi: String = "") = "addword?hanzi=${Uri.encode(hanzi)}"
}

/** Điều hướng dùng chung cho mọi màn hình. */
class Nav(private val nav: NavHostController) {
    fun back() = nav.popBackStack()
    fun go(route: String) = nav.navigate(route) { launchSingleTop = true }
    fun tab(route: String) = nav.navigate(route) {
        popUpTo(nav.graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

private data class Tab(val route: String, val label: String, val icon: ImageVector)

private val tabs = listOf(
    Tab(Routes.HOME, "Trang chủ", Icons.Filled.Home),
    Tab(Routes.COURSE, "Lộ trình", Icons.Filled.Map),
    Tab(Routes.REVIEW, "Ôn tập", Icons.Filled.Style),
    Tab(Routes.DICT, "Tra từ", Icons.Filled.Search),
    Tab(Routes.MORE, "Thêm", Icons.Filled.MoreHoriz),
)

@Composable
fun AppNav(startOnboarding: Boolean) {
    val navController = rememberNavController()
    val nav = Nav(navController)
    val entry by navController.currentBackStackEntryAsState()
    val current = entry?.destination?.route
    val repo = LocalContainer.current.repository
    // Đếm lại khi đổi màn hình để thẻ "đến hạn theo phút" cũng được tính.
    val dueFlow = remember(current) { repo.dueCount() }
    val due by dueFlow.collectAsState(initial = 0)

    Scaffold(
        bottomBar = {
            if (tabs.any { it.route == current }) {
                NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
                    tabs.forEach { t ->
                        NavigationBarItem(
                            selected = current == t.route,
                            onClick = { nav.tab(t.route) },
                            icon = {
                                if (t.route == Routes.REVIEW && due > 0) {
                                    BadgedBox(badge = { Badge { Text(if (due > 99) "99+" else "$due") } }) {
                                        Icon(t.icon, contentDescription = t.label)
                                    }
                                } else Icon(t.icon, contentDescription = t.label)
                            },
                            label = { Text(t.label) },
                        )
                    }
                }
            }
        },
    ) { padding ->
        NavHost(
            navController,
            startDestination = if (startOnboarding) Routes.ONBOARDING else Routes.HOME,
            modifier = Modifier.padding(bottom = padding.calculateBottomPadding()),
        ) {
            composable(Routes.ONBOARDING) {
                OnboardingScreen(onDone = {
                    navController.navigate(Routes.HOME) { popUpTo(Routes.ONBOARDING) { inclusive = true } }
                })
            }
            composable(Routes.HOME) { HomeScreen(nav) }
            composable(Routes.COURSE) { CourseScreen(nav) }
            composable(Routes.REVIEW) { ReviewScreen(nav) }
            composable(Routes.DICT) { DictScreen(nav) }
            composable(Routes.MORE) { MoreScreen(nav) }
            composable(
                Routes.LESSON,
                arguments = listOf(navArgument("level") { type = NavType.IntType }, navArgument("lesson") { type = NavType.IntType }),
            ) { e ->
                LessonScreen(nav, e.arguments!!.getInt("level"), e.arguments!!.getInt("lesson"))
            }
            composable(Routes.WORD) { e -> WordScreen(nav, Uri.decode(e.arguments?.getString("hanzi") ?: "")) }
            composable(Routes.WRITING) { e -> WritingScreen(nav, Uri.decode(e.arguments?.getString("text") ?: "")) }
            composable(Routes.QUIZ) { QuizScreen(nav) }
            composable(Routes.PINYIN) { PinyinScreen(nav) }
            composable(Routes.MY_WORDS) { MyWordsScreen(nav) }
            composable(Routes.ADD_WORD, arguments = listOf(navArgument("hanzi") { defaultValue = "" })) { e ->
                AddWordScreen(nav, Uri.decode(e.arguments?.getString("hanzi") ?: ""))
            }
            composable(Routes.STATS) { StatsScreen(nav) }
            composable(Routes.SETTINGS) { SettingsScreen(nav) }
            composable(Routes.GRAMMAR, arguments = listOf(navArgument("id") { type = NavType.IntType })) { e ->
                GrammarScreen(nav, e.arguments!!.getInt("id"))
            }
            composable(Routes.READING, arguments = listOf(navArgument("id") { type = NavType.IntType })) { e ->
                ReadingScreen(nav, e.arguments!!.getInt("id"))
            }
            composable(Routes.READINGS) { ReadingListScreen(nav) }
            composable(Routes.LEECHES) { vn.hoctiengtrung.ui.review.LeechScreen(nav) }
            composable(Routes.SENTENCES) { vn.hoctiengtrung.ui.practice.SentencePracticeScreen(nav) }
            composable(Routes.EXAM) { vn.hoctiengtrung.ui.practice.ExamScreen(nav) }
            composable(Routes.SPEAKING) { vn.hoctiengtrung.ui.practice.SpeakingScreen(nav) }
            composable(Routes.SENTENCE_WRITING) { vn.hoctiengtrung.ui.practice.SentenceWritingScreen(nav) }
        }
    }
}
