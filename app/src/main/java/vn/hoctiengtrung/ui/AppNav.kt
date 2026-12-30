package vn.hoctiengtrung.ui

import androidx.lifecycle.Lifecycle
import vn.hoctiengtrung.data.WordFilter
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.runtime.mutableStateOf
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.Box
import vn.hoctiengtrung.ui.theme.extraColors
import vn.hoctiengtrung.ui.components.Motion
import androidx.navigation.NavBackStackEntry
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.drawBehind
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.fadeOut
import androidx.compose.animation.fadeIn
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.Animatable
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
import vn.hoctiengtrung.ui.dict.CharScreen
import vn.hoctiengtrung.ui.dict.DictScreen
import vn.hoctiengtrung.ui.dict.RadicalQuizScreen
import vn.hoctiengtrung.ui.dict.RadicalScreen
import vn.hoctiengtrung.ui.dict.RadicalsScreen
import vn.hoctiengtrung.ui.dict.WordScreen
import vn.hoctiengtrung.ui.home.HomeScreen
import vn.hoctiengtrung.ui.home.OnboardingScreen
import vn.hoctiengtrung.ui.more.GuideScreen
import vn.hoctiengtrung.ui.more.MoreScreen
import vn.hoctiengtrung.ui.mywords.AddWordScreen
import vn.hoctiengtrung.ui.mywords.MyWordsScreen
import vn.hoctiengtrung.ui.pinyin.PinyinScreen
import vn.hoctiengtrung.ui.reading.ReadingListScreen
import vn.hoctiengtrung.ui.reading.ReadingScreen
import vn.hoctiengtrung.reminder.levelName
import vn.hoctiengtrung.ui.practice.ConfuseListScreen
import vn.hoctiengtrung.ui.grammar.GrammarListScreen
import vn.hoctiengtrung.ui.practice.SetHubScreen
import vn.hoctiengtrung.ui.practice.SetListScreen
import vn.hoctiengtrung.ui.practice.SetRunScreen
import vn.hoctiengtrung.ui.practice.RolePlayScreen
import vn.hoctiengtrung.ui.practice.SituationListScreen
import vn.hoctiengtrung.ui.practice.SituationScreen
import vn.hoctiengtrung.ui.practice.WorkScreen
import vn.hoctiengtrung.ui.practice.SpeakExamListScreen
import vn.hoctiengtrung.ui.practice.SpeakExamScreen
import vn.hoctiengtrung.ui.practice.ConfuseQuizScreen
import vn.hoctiengtrung.ui.practice.ConfuseScreen
import vn.hoctiengtrung.ui.practice.MistakeDrillScreen
import vn.hoctiengtrung.ui.practice.MistakeTopicsScreen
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
    /** Mở Cài đặt với một phần mở sẵn: hoc, giong, dulieu. */
    const val SETTINGS_PART = "settings/{part}"
    const val GUIDE = "guide"
    const val GRAMMAR = "grammar/{id}"
    const val READING = "reading/{id}"
    const val READINGS = "readings"
    const val SENTENCES = "sentences"
    const val EXAM = "exam"
    const val QUICK_TEST = "quicktest"
    const val TOPICS = "topics"
    const val SPEAKING = "speaking"
    const val SENTENCE_WRITING = "sentencewriting"
    const val LEECHES = "leeches"

    const val CHAR = "char/{ch}"
    const val RADICALS = "radicals"
    const val RADICAL = "radicals/{no}"
    const val RADICAL_QUIZ = "radicalquiz/{mode}"
    const val CONFUSE_LIST = "confuse"
    const val CONFUSE = "confuse/{id}"
    const val CONFUSE_QUIZ = "confusequiz/{mode}"
    const val DICTATION = "dictation"
    const val GRAMMAR_PRACTICE = "grammarpractice"
    const val LISTENS = "listen"
    const val LISTEN = "listen/{id}"
    fun listen(id: Int) = "listen/$id"
    const val GRAMMARS = "grammar"
    const val SETS = "sets/{tool}/{level}/{by}/{key}"
    const val SET_RUN = "sets/{tool}/{level}/{by}/{key}/{no}"
    const val SITUATIONS = "situations"
    const val SITUATION = "situations/{id}"
    const val WORK = "work"
    const val WORK_TALK = "work/{id}"
    const val ROLE_PLAY = "roleplay/{kind}/{id}"
    const val TONES = "tones"
    const val SPEAK_EXAMS = "speakexam"
    const val SPEAK_EXAM = "speakexam/{id}"
    /** [by] = tên [vn.hoctiengtrung.data.SetBy], hoặc "q" cho lượt làm nhanh. */
    fun sets(tool: String, level: Int, by: String, key: String) = "sets/$tool/$level/$by/$key"
    fun setRun(tool: String, level: Int, by: String, key: String, no: Int) = "sets/$tool/$level/$by/$key/$no"
    /** [kind]: st = Tình huống, wk = Đi làm. */
    fun talk(kind: String, id: Int) = if (kind == "wk") "work/$id" else "situations/$id"
    fun rolePlay(kind: String, id: Int) = "roleplay/$kind/$id"
    fun speakExam(id: Int) = "speakexam/$id"
    const val MISTAKE_TOPICS = "mistakes"
    const val MISTAKES = "mistakes/{code}"
    fun confuse(id: Int) = "confuse/$id"
    fun confuseQuiz(mode: String) = "confusequiz/$mode"
    fun mistakes(code: String) = "mistakes/$code"
    fun char(ch: String) = "char/${Uri.encode(ch)}"
    fun radical(no: Int) = "radicals/$no"
    fun radicalQuiz(mode: String) = "radicalquiz/$mode"

    fun lesson(level: Int, lesson: Int) = "lesson/$level/$lesson"
    fun grammar(id: Int) = "grammar/$id"
    const val WORDS = "words/{level}/{cls}/{topic}"
    fun topic(id: Int, level: Int = 0) = words(WordFilter(level = level, topic = id))
    fun words(f: WordFilter) = "words/${f.level}/${f.cls.ifEmpty { "-" }}/${f.topic}"
    fun reading(id: Int) = "reading/$id"
    fun item(item: PathItem) = when (item) {
        is PathItem.Vocab -> lesson(item.level, item.lesson)
        is PathItem.Grammar -> grammar(item.id)
        is PathItem.Reading -> reading(item.id)
    }

    /** Nhãn nút "Tiếp theo: …". */
    fun nextLabel(item: PathItem) = "Tiếp theo: " + label(item)

    fun label(item: PathItem) = when (item) {
        is PathItem.Vocab -> "${levelName(item.level)} · Bài ${item.lesson}" + if (item.title.isEmpty()) "" else ": ${item.title}"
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
    /** Mở thêm một màn cùng loại (kho từ vựng chia nhỏ dần): Back quay lại từng bước. Bấm đúp không mở hai lần. */
    fun push(route: String) {
        if (nav.currentBackStackEntry?.lifecycle?.currentState == Lifecycle.State.RESUMED) nav.navigate(route)
    }
    /** Thay màn đang mở bằng màn khác cùng loại (bài sau của nhóm câu): Back không quay lại bài cũ. */
    fun replace(route: String) {
        val here = nav.currentBackStackEntry ?: return
        if (here.lifecycle.currentState == Lifecycle.State.RESUMED) nav.navigate(route) { popUpTo(here.destination.id) { inclusive = true } }
    }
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

private fun isTab(e: NavBackStackEntry) = tabs.any { it.route == e.destination.route }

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

    // Khung hình đầu chưa có màn nào: coi như đang ở tab để thanh điều hướng có mặt ngay lúc mở app.
    val onTab = if (current == null) !startOnboarding else tabs.any { it.route == current }
    val line = MaterialTheme.colorScheme.outlineVariant

    Scaffold(
        bottomBar = {
            // Vào màn trong: thanh hạ xuống; quay lại: thanh lên, cùng nhịp với màn đang trượt.
            AnimatedVisibility(
                onTab,
                enter = slideInVertically(tween(Motion.MID, easing = Motion.out)) { it / 2 } + fadeIn(tween(Motion.MID)),
                exit = slideOutVertically(tween(Motion.FAST)) { it / 2 } + fadeOut(tween(Motion.FAST)),
            ) {
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                    modifier = Modifier.drawBehind { drawLine(line, Offset.Zero, Offset(size.width, 0f), 1.dp.toPx()) },
                ) {
                    tabs.forEach { t ->
                        // Biểu tượng nảy nhẹ khi được chọn.
                        val pop = remember { Animatable(1f) }
                        LaunchedEffect(current == t.route) { if (current == t.route) { pop.snapTo(.8f); pop.animateTo(1f, tween(Motion.SLOW, easing = Motion.spring)) } }
                        val iconMod = Modifier.graphicsLayer { scaleX = pop.value; scaleY = pop.value }
                        NavigationBarItem(
                            selected = current == t.route,
                            onClick = { nav.tab(t.route) },
                            icon = {
                                if (t.route == Routes.REVIEW && due > 0) {
                                    BadgedBox(badge = { Badge(containerColor = extraColors.gold, contentColor = Color(0xFF3A2300)) { Text(if (due > 99) "99+" else "$due") } }) {
                                        Icon(t.icon, contentDescription = null, modifier = iconMod)
                                    }
                                } else Icon(t.icon, contentDescription = null, modifier = iconMod)
                            },
                            label = { Text(t.label) },
                        )
                    }
                }
            }
        },
    ) { padding ->
        // Màn tab luôn chừa sẵn chỗ thanh điều hướng, kể cả khung hình đầu lúc thanh chưa kịp hiện: không giật, không lệch chỗ đang cuộn.
        val system = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        val measured = remember { mutableStateOf(0.dp) }
        if (onTab && padding.calculateBottomPadding() > system) measured.value = padding.calculateBottomPadding()
        val tabSpace = Modifier.padding(bottom = if (measured.value > 0.dp) measured.value else 80.dp + system)
        NavHost(
            navController,
            startDestination = if (startOnboarding) Routes.ONBOARDING else Routes.HOME,
            // Màn trong có Scaffold riêng tự chừa lề dưới, nhờ vậy bảng đáp án phủ kín tới mép màn hình.
            // Vào sâu: trượt từ phải; quay lại: màn cũ lùi về phải; đổi tab: mờ dần.
            enterTransition = { if (isTab(targetState)) fadeIn(tween(Motion.MID)) else slideInHorizontally(tween(Motion.SLOW, easing = Motion.out)) { it / 6 } + fadeIn(tween(Motion.MID)) },
            exitTransition = { fadeOut(tween(Motion.FAST)) },
            popEnterTransition = { if (isTab(initialState)) fadeIn(tween(Motion.MID)) else slideInHorizontally(tween(Motion.SLOW, easing = Motion.out)) { -it / 6 } + fadeIn(tween(Motion.MID)) },
            popExitTransition = {
                if (isTab(initialState)) fadeOut(tween(Motion.FAST))
                else slideOutHorizontally(tween(Motion.MID, easing = Motion.out)) { it / 6 } + fadeOut(tween(Motion.FAST))
            },
        ) {
            composable(Routes.ONBOARDING) {
                OnboardingScreen(onDone = {
                    navController.navigate(Routes.HOME) { popUpTo(Routes.ONBOARDING) { inclusive = true } }
                })
            }
            composable(Routes.HOME) { Box(tabSpace) { HomeScreen(nav) } }
            composable(Routes.COURSE) { Box(tabSpace) { CourseScreen(nav) } }
            composable(Routes.REVIEW) { Box(tabSpace) { ReviewScreen(nav) } }
            composable(Routes.DICT) { Box(tabSpace) { DictScreen(nav) } }
            composable(Routes.MORE) { Box(tabSpace) { MoreScreen(nav) } }
            composable(
                Routes.LESSON,
                arguments = listOf(navArgument("level") { type = NavType.IntType }, navArgument("lesson") { type = NavType.IntType }),
            ) { e ->
                LessonScreen(nav, e.arguments!!.getInt("level"), e.arguments!!.getInt("lesson"))
            }
            composable(Routes.WORD) { e -> WordScreen(nav, Uri.decode(e.arguments?.getString("hanzi") ?: "")) }
            composable(Routes.WRITING) { e -> WritingScreen(nav, Uri.decode(e.arguments?.getString("text") ?: "")) }
            composable(Routes.QUIZ) { SetHubScreen(nav, "tv") }
            composable(Routes.PINYIN) { PinyinScreen(nav) }
            composable(Routes.MY_WORDS) { MyWordsScreen(nav) }
            composable(Routes.ADD_WORD, arguments = listOf(navArgument("hanzi") { defaultValue = "" })) { e ->
                AddWordScreen(nav, Uri.decode(e.arguments?.getString("hanzi") ?: ""))
            }
            composable(Routes.STATS) { StatsScreen(nav) }
            composable(Routes.SETTINGS) { SettingsScreen(nav) }
            composable(Routes.SETTINGS_PART) { e -> SettingsScreen(nav, e.arguments?.getString("part").orEmpty()) }
            composable(Routes.GUIDE) { GuideScreen(nav) }
            composable(Routes.GRAMMAR, arguments = listOf(navArgument("id") { type = NavType.IntType })) { e ->
                GrammarScreen(nav, e.arguments!!.getInt("id"))
            }
            composable(Routes.READING, arguments = listOf(navArgument("id") { type = NavType.IntType })) { e ->
                ReadingScreen(nav, e.arguments!!.getInt("id"))
            }
            composable(Routes.READINGS) { ReadingListScreen(nav) }
            composable(Routes.LEECHES) { vn.hoctiengtrung.ui.review.LeechScreen(nav) }
            composable(Routes.SENTENCES) { SetHubScreen(nav, "lc") }
            composable(Routes.EXAM) { vn.hoctiengtrung.ui.practice.ExamScreen(nav) }
            composable(Routes.QUICK_TEST) { vn.hoctiengtrung.ui.practice.QuickTestScreen(nav) }
            composable(Routes.CHAR) { e -> CharScreen(nav, Uri.decode(e.arguments?.getString("ch") ?: "")) }
            composable(Routes.RADICALS) { RadicalsScreen(nav) }
            composable(Routes.RADICAL, arguments = listOf(navArgument("no") { type = NavType.IntType })) { e -> RadicalScreen(nav, e.arguments!!.getInt("no")) }
            composable(Routes.RADICAL_QUIZ) { e -> RadicalQuizScreen(nav, e.arguments?.getString("mode") ?: "common") }
            composable(Routes.CONFUSE_LIST) { ConfuseListScreen(nav) }
            composable(Routes.CONFUSE, arguments = listOf(navArgument("id") { type = NavType.IntType })) { e -> ConfuseScreen(nav, e.arguments!!.getInt("id")) }
            composable(Routes.CONFUSE_QUIZ) { e -> ConfuseQuizScreen(nav, e.arguments?.getString("mode") ?: "l1") }
            composable(Routes.MISTAKE_TOPICS) { MistakeTopicsScreen(nav) }
            composable(Routes.MISTAKES) { e -> MistakeDrillScreen(nav, e.arguments?.getString("code") ?: "all") }
            composable(Routes.DICTATION) { SetHubScreen(nav, "nc") }
            composable(Routes.GRAMMAR_PRACTICE) { SetHubScreen(nav, "np") }
            composable(Routes.LISTENS) { vn.hoctiengtrung.ui.practice.ListenListScreen(nav) }
            composable(Routes.LISTEN, arguments = listOf(navArgument("id") { type = NavType.IntType })) { e -> vn.hoctiengtrung.ui.practice.ListenRunScreen(nav, e.arguments!!.getInt("id")) }
            composable(Routes.SETS, arguments = listOf(navArgument("level") { type = NavType.IntType })) { e ->
                val a = e.arguments!!
                SetListScreen(nav, a.getString("tool").orEmpty(), a.getInt("level"), a.getString("by").orEmpty(), a.getString("key").orEmpty())
            }
            composable(Routes.SET_RUN, arguments = listOf(navArgument("level") { type = NavType.IntType }, navArgument("no") { type = NavType.IntType })) { e ->
                val a = e.arguments!!
                SetRunScreen(nav, a.getString("tool").orEmpty(), a.getInt("level"), a.getString("by").orEmpty(), a.getString("key").orEmpty(), a.getInt("no"))
            }
            composable(Routes.GRAMMARS) { GrammarListScreen(nav) }
            composable(Routes.SITUATIONS) { SituationListScreen(nav) }
            composable(Routes.SITUATION, arguments = listOf(navArgument("id") { type = NavType.IntType })) { e -> SituationScreen(nav, "st", e.arguments!!.getInt("id")) }
            composable(Routes.WORK) { WorkScreen(nav) }
            composable(Routes.WORK_TALK, arguments = listOf(navArgument("id") { type = NavType.IntType })) { e -> SituationScreen(nav, "wk", e.arguments!!.getInt("id")) }
            composable(Routes.TONES) { SetHubScreen(nav, "td") }
            composable(Routes.ROLE_PLAY, arguments = listOf(navArgument("id") { type = NavType.IntType })) { e -> RolePlayScreen(nav, e.arguments!!.getString("kind")!!, e.arguments!!.getInt("id")) }
            composable(Routes.SPEAK_EXAMS) { SpeakExamListScreen(nav) }
            composable(Routes.SPEAK_EXAM, arguments = listOf(navArgument("id") { type = NavType.IntType })) { e -> SpeakExamScreen(nav, e.arguments!!.getInt("id")) }
            composable(Routes.TOPICS) { vn.hoctiengtrung.ui.dict.TopicListScreen(nav) }
            composable(Routes.WORDS, arguments = listOf(navArgument("level") { type = NavType.IntType }, navArgument("topic") { type = NavType.IntType })) { e ->
                val a = e.arguments!!
                vn.hoctiengtrung.ui.dict.BrowseScreen(nav, WordFilter(a.getInt("level"), a.getString("cls").orEmpty().removePrefix("-"), a.getInt("topic")))
            }
            composable(Routes.SPEAKING) { SetHubScreen(nav, "ln") }
            composable(Routes.SENTENCE_WRITING) { SetHubScreen(nav, "vc") }
        }
    }
}
