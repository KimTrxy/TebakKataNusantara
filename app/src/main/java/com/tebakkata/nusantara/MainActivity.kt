package com.tebakkata.nusantara

import android.animation.AnimatorSet
import android.animation.ObjectAnimator
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.view.animation.OvershootInterpolator
import android.widget.FrameLayout
import android.widget.GridLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.RelativeLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdListener
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback
import kotlin.random.Random

class MainActivity : AppCompatActivity() {

    private lateinit var rootContainer: FrameLayout
    private lateinit var rootLayout: LinearLayout
    private lateinit var layoutHome: LinearLayout
    private lateinit var layoutGame: LinearLayout
    private lateinit var homeHeader: RelativeLayout
    private lateinit var gameHeader: RelativeLayout
    private lateinit var levelPlaqueContainer: FrameLayout
    private lateinit var headerMiniProgress: ProgressBar

    private lateinit var tvHomeCoins: TextView
    private lateinit var tvHomeProgress: TextView
    private lateinit var progressLevels: ProgressBar
    private lateinit var btnPlayContinue: LinearLayout
    private lateinit var tvBtnPlayContinue: TextView
    private lateinit var levelGrid: GridLayout

    private lateinit var tvLevel: TextView
    private lateinit var tvCoins: TextView
    private lateinit var tvCategory: TextView
    private lateinit var tvClue: TextView
    private lateinit var tvFeedback: TextView
    private lateinit var answerContainer: LinearLayout
    private lateinit var poolRow1: LinearLayout
    private lateinit var poolRow2: LinearLayout
    private lateinit var bottomAdWrapper: LinearLayout
    private lateinit var adViewContainer: FrameLayout

    private lateinit var victoryOverlay: FrameLayout
    private lateinit var victoryCardWrapper: FrameLayout
    private lateinit var victoryWordContainer: LinearLayout
    private lateinit var tvVictoryReward: TextView
    private lateinit var btnVictoryNext: LinearLayout
    private lateinit var btnVictoryHome: LinearLayout

    private var currentLevelIndex = 0
    private var maxUnlockedLevel = 0
    private var coins = 100
    private lateinit var currentPuzzle: WordPuzzle

    private val answerSlots = mutableListOf<TextView>()
    private val slotSourcePoolIndex = mutableListOf<Int>()
    private val poolButtons = mutableListOf<TextView>()
    private val poolLetters = mutableListOf<Char>()
    private val lockedSlotIndices = mutableSetOf<Int>()

    private var bannerAdView: AdView? = null
    private var rewardedAd: RewardedAd? = null
    private var interstitialAd: InterstitialAd? = null
    private val adRetryHandler = Handler(Looper.getMainLooper())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableImmersiveFullscreen()
        setContentView(R.layout.activity_main)

        bindViews()
        applyCustomDrawablesAndInsets()
        loadProgress()

        MobileAds.initialize(this) {
            adViewContainer.post { loadBannerAd() }
            loadRewardedAd()
            loadInterstitialAd()
        }

        setupButtons()
        setupBackNavigation()
        loadLevel(currentLevelIndex)
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            enableImmersiveFullscreen()
        }
    }

    private fun enableImmersiveFullscreen() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            window.attributes.layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
        window.statusBarColor = Color.TRANSPARENT
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.statusBars())
    }

    private fun bindViews() {
        rootContainer = findViewById(R.id.rootContainer)
        rootLayout = findViewById(R.id.rootLayout)
        layoutHome = findViewById(R.id.layoutHome)
        layoutGame = findViewById(R.id.layoutGame)
        homeHeader = findViewById(R.id.homeHeader)
        gameHeader = findViewById(R.id.gameHeader)
        levelPlaqueContainer = findViewById(R.id.levelPlaqueContainer)
        headerMiniProgress = findViewById(R.id.headerMiniProgress)

        tvHomeCoins = findViewById(R.id.tvHomeCoins)
        tvHomeProgress = findViewById(R.id.tvHomeProgress)
        progressLevels = findViewById(R.id.progressLevels)
        btnPlayContinue = findViewById(R.id.btnPlayContinue)
        tvBtnPlayContinue = findViewById(R.id.tvBtnPlayContinue)
        levelGrid = findViewById(R.id.levelGrid)

        tvLevel = findViewById(R.id.tvLevel)
        tvCoins = findViewById(R.id.tvCoins)
        tvCategory = findViewById(R.id.tvCategory)
        tvClue = findViewById(R.id.tvClue)
        tvFeedback = findViewById(R.id.tvFeedback)
        answerContainer = findViewById(R.id.answerContainer)
        poolRow1 = findViewById(R.id.poolRow1)
        poolRow2 = findViewById(R.id.poolRow2)
        bottomAdWrapper = findViewById(R.id.bottomAdWrapper)
        adViewContainer = findViewById(R.id.adViewContainer)

        victoryOverlay = findViewById(R.id.victoryOverlay)
        victoryCardWrapper = findViewById(R.id.victoryCardWrapper)
        victoryWordContainer = findViewById(R.id.victoryWordContainer)
        tvVictoryReward = findViewById(R.id.tvVictoryReward)
        btnVictoryNext = findViewById(R.id.btnVictoryNext)
        btnVictoryHome = findViewById(R.id.btnVictoryHome)
    }

    private fun getSystemStatusBarHeight(): Int {
        val resId = resources.getIdentifier("status_bar_height", "dimen", "android")
        return if (resId > 0) resources.getDimensionPixelSize(resId) else dpToPx(32)
    }

    private fun applyCustomDrawablesAndInsets() {
        rootLayout.background = BatikBackgroundDrawable()
        levelPlaqueContainer.background = LevelPlaqueDrawable()

        val baseStatusHeight = getSystemStatusBarHeight()
        val sidePad = dpToPx(14)
        val bottomHeaderPad = dpToPx(12)
        val initialTopPad = baseStatusHeight + dpToPx(8)

        // Terapkan jarak aman langsung sejak awal sebelum layar digambar
        homeHeader.setPadding(sidePad, initialTopPad, sidePad, bottomHeaderPad)
        gameHeader.setPadding(sidePad, initialTopPad, sidePad, bottomHeaderPad)

        ViewCompat.setOnApplyWindowInsetsListener(rootContainer) { _, windowInsets ->
            val ignoring = windowInsets.getInsetsIgnoringVisibility(
                WindowInsetsCompat.Type.displayCutout() or WindowInsetsCompat.Type.statusBars()
            )
            val cutoutTop = windowInsets.getInsets(WindowInsetsCompat.Type.displayCutout()).top
            val navBottom = windowInsets.getInsets(WindowInsetsCompat.Type.navigationBars()).bottom

            val safeTop = maxOf(baseStatusHeight, ignoring.top, cutoutTop)
            val topPadding = safeTop + dpToPx(8)

            homeHeader.setPadding(sidePad, topPadding, sidePad, bottomHeaderPad)
            gameHeader.setPadding(sidePad, topPadding, sidePad, bottomHeaderPad)
            bottomAdWrapper.setPadding(dpToPx(12), dpToPx(6), dpToPx(12), navBottom + dpToPx(6))

            windowInsets
        }
    }

    private fun setupButtons() {
        findViewById<FrameLayout>(R.id.btnHome).setOnClickListener {
            showHomeScreen()
        }
        btnPlayContinue.setOnClickListener {
            val targetIdx = maxUnlockedLevel.coerceAtMost(WordBank.puzzles.size - 1)
            showGameScreen(targetIdx)
        }
        findViewById<LinearLayout>(R.id.btnClear).setOnClickListener { clearUnlockedSlots() }
        findViewById<LinearLayout>(R.id.btnShuffle).setOnClickListener { shufflePoolLetters() }
        findViewById<LinearLayout>(R.id.btnHint).setOnClickListener { useHint() }
        findViewById<LinearLayout>(R.id.btnWatchAd).setOnClickListener { showRewardedAd() }

        btnVictoryNext.setOnClickListener {
            victoryOverlay.visibility = View.GONE
            if (currentLevelIndex % 5 == 0) {
                showInterstitialThenNextLevel()
            } else {
                loadLevel(currentLevelIndex)
            }
        }

        btnVictoryHome.setOnClickListener {
            victoryOverlay.visibility = View.GONE
            showHomeScreen()
        }
    }

    private fun setupBackNavigation() {
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (victoryOverlay.visibility == View.VISIBLE) {
                    return
                }
                if (layoutGame.visibility == View.VISIBLE) {
                    showHomeScreen()
                } else {
                    finish()
                }
            }
        })
    }

    private fun showHomeScreen() {
        updateHeaderUI()
        buildLevelGrid()
        layoutGame.visibility = View.GONE
        layoutHome.visibility = View.VISIBLE
    }

    private fun showGameScreen(levelIndex: Int) {
        currentLevelIndex = levelIndex
        loadLevel(currentLevelIndex)
        layoutHome.visibility = View.GONE
        layoutGame.visibility = View.VISIBLE
    }

    private fun buildLevelGrid() {
        levelGrid.removeAllViews()
        val totalLevels = WordBank.puzzles.size
        val completedCount = maxUnlockedLevel.coerceAtMost(totalLevels)
        val activeLevelNumber = (maxUnlockedLevel + 1).coerceAtMost(totalLevels)

        tvHomeProgress.text = "Progres Selesai: $completedCount / $totalLevels Level"
        progressLevels.max = totalLevels
        progressLevels.progress = completedCount
        tvBtnPlayContinue.text = "LANJUTKAN LEVEL $activeLevelNumber"

        val screenWidth = resources.displayMetrics.widthPixels - dpToPx(32)
        val marginPx = dpToPx(5)
        val cellSize = ((screenWidth - (marginPx * 8)) / 4).coerceAtLeast(dpToPx(64))

        for (i in 0 until totalLevels) {
            val isCompleted = i < maxUnlockedLevel
            val isCurrent = i == maxUnlockedLevel

            val tileContainer = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                layoutParams = GridLayout.LayoutParams().apply {
                    width = cellSize
                    height = cellSize
                    setMargins(marginPx, marginPx, marginPx, marginPx)
                }
                background = when {
                    isCompleted -> ContextCompat.getDrawable(this@MainActivity, R.drawable.bg_tile_hint)
                    isCurrent -> ContextCompat.getDrawable(this@MainActivity, R.drawable.bg_tile_answer)
                    else -> ContextCompat.getDrawable(this@MainActivity, R.drawable.bg_tile_locked)
                }
                setOnClickListener {
                    if (isCompleted || isCurrent) {
                        showGameScreen(i)
                    } else {
                        Toast.makeText(
                            this@MainActivity,
                            "Selesaikan Level $activeLevelNumber terlebih dahulu!",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
            }

            val tvNum = TextView(this).apply {
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                )
                gravity = Gravity.CENTER
                textAlignment = View.TEXT_ALIGNMENT_CENTER
                text = "${i + 1}"
                textSize = 20f
                setTypeface(null, Typeface.BOLD)
                setTextColor(
                    when {
                        isCompleted -> Color.WHITE
                        isCurrent -> Color.parseColor("#4E2A00")
                        else -> Color.parseColor("#607D8B")
                    }
                )
            }
            tileContainer.addView(tvNum)

            val statusIcon = ImageView(this).apply {
                layoutParams = LinearLayout.LayoutParams(dpToPx(18), dpToPx(18)).apply {
                    gravity = Gravity.CENTER_HORIZONTAL
                    topMargin = dpToPx(3)
                }
                when {
                    isCompleted -> setImageResource(R.drawable.ic_star)
                    isCurrent -> setImageResource(R.drawable.ic_play)
                    else -> setImageResource(R.drawable.ic_lock)
                }
            }
            tileContainer.addView(statusIcon)

            levelGrid.addView(tileContainer)
        }
    }

    private fun loadProgress() {
        val prefs = getSharedPreferences("tebak_kata_prefs", Context.MODE_PRIVATE)
        currentLevelIndex = prefs.getInt("level_index", 0)
        maxUnlockedLevel = prefs.getInt("max_unlocked_level", currentLevelIndex)
        if (currentLevelIndex > maxUnlockedLevel) {
            maxUnlockedLevel = currentLevelIndex
        }
        coins = prefs.getInt("coins", 100)
        updateHeaderUI()
    }

    private fun saveProgress() {
        getSharedPreferences("tebak_kata_prefs", Context.MODE_PRIVATE).edit()
            .putInt("level_index", currentLevelIndex)
            .putInt("max_unlocked_level", maxUnlockedLevel)
            .putInt("coins", coins)
            .apply()
    }

    private fun updateHeaderUI() {
        tvLevel.text = "LEVEL ${currentLevelIndex + 1}"
        tvCoins.text = "$coins KOIN"
        tvHomeCoins.text = "$coins KOIN"
        headerMiniProgress.max = WordBank.puzzles.size
        headerMiniProgress.progress = (maxUnlockedLevel + 1).coerceAtMost(WordBank.puzzles.size)
    }

    private fun loadLevel(index: Int) {
        currentPuzzle = WordBank.puzzles[index % WordBank.puzzles.size]
        updateHeaderUI()
        tvCategory.text = "KATEGORI: ${currentPuzzle.category}"
        tvClue.text = currentPuzzle.clue
        tvFeedback.visibility = View.GONE

        lockedSlotIndices.clear()
        buildAnswerSlots(currentPuzzle.word.length)
        buildLetterPool(currentPuzzle.word)
    }

    private fun createEmptySlotDrawable(): GradientDrawable {
        return GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dpToPx(8).toFloat()
            setColor(Color.parseColor("#FFFBF2"))
            setStroke(dpToPx(2), Color.parseColor("#D4B483"), dpToPx(5).toFloat(), dpToPx(3).toFloat())
        }
    }

    private fun buildAnswerSlots(wordLength: Int) {
        answerContainer.removeAllViews()
        answerSlots.clear()
        slotSourcePoolIndex.clear()

        val screenWidth = resources.displayMetrics.widthPixels - dpToPx(36)
        val marginPx = if (wordLength >= 9) dpToPx(2) else dpToPx(4)
        val maxBoxSize = dpToPx(50)
        val calculatedSize = ((screenWidth - (wordLength * marginPx * 2)) / wordLength)
            .coerceAtMost(maxBoxSize)
            .coerceAtLeast(dpToPx(26))

        for (i in 0 until wordLength) {
            val slot = TextView(this).apply {
                layoutParams = LinearLayout.LayoutParams(calculatedSize, calculatedSize).apply {
                    setMargins(marginPx, 0, marginPx, 0)
                }
                gravity = Gravity.CENTER
                text = ""
                textSize = when {
                    wordLength >= 11 -> 15f
                    wordLength >= 9 -> 17f
                    else -> 22f
                }
                setTypeface(null, Typeface.BOLD)
                setTextColor(Color.parseColor("#4E2A00"))
                background = createEmptySlotDrawable()
                setOnClickListener { onAnswerSlotClicked(i) }
            }
            answerSlots.add(slot)
            slotSourcePoolIndex.add(-1)
            answerContainer.addView(slot)
        }
    }

    private fun buildLetterPool(targetWord: String) {
        poolRow1.removeAllViews()
        poolRow2.removeAllViews()
        poolButtons.clear()
        poolLetters.clear()

        val columns = if (targetWord.length > 12) 7 else 6
        val totalPoolSize = columns * 2
        val alphabet = "ABCDEFGHIJKLMNOPQRSTUVWXYZ"
        val letters = targetWord.toMutableList()
        while (letters.size < totalPoolSize) {
            letters.add(alphabet[Random.nextInt(alphabet.length)])
        }
        letters.shuffle()
        poolLetters.addAll(letters)

        val screenWidth = resources.displayMetrics.widthPixels - dpToPx(36)
        val marginPx = dpToPx(4)
        val tileSize = ((screenWidth - (columns * marginPx * 2)) / columns)
            .coerceAtMost(dpToPx(54))
            .coerceAtLeast(dpToPx(42))

        for (i in 0 until totalPoolSize) {
            val tile = TextView(this).apply {
                layoutParams = LinearLayout.LayoutParams(tileSize, tileSize).apply {
                    setMargins(marginPx, 0, marginPx, 0)
                }
                gravity = Gravity.CENTER
                text = poolLetters[i].toString()
                textSize = 22f
                setTypeface(null, Typeface.BOLD)
                setTextColor(Color.parseColor("#4E2A00"))
                background = ContextCompat.getDrawable(this@MainActivity, R.drawable.bg_tile_gold)
                setOnClickListener { onPoolLetterClicked(i) }
            }
            poolButtons.add(tile)
            if (i < columns) poolRow1.addView(tile) else poolRow2.addView(tile)
        }
    }

    private fun onPoolLetterClicked(poolIndex: Int) {
        val poolBtn = poolButtons[poolIndex]
        if (!poolBtn.isEnabled) return

        val emptySlotIndex = answerSlots.indexOfFirst { it.text.isEmpty() }
        if (emptySlotIndex == -1) return

        answerSlots[emptySlotIndex].text = poolLetters[poolIndex].toString()
        answerSlots[emptySlotIndex].background = ContextCompat.getDrawable(this, R.drawable.bg_tile_answer)
        slotSourcePoolIndex[emptySlotIndex] = poolIndex

        poolBtn.isEnabled = false
        poolBtn.alpha = 0.25f

        checkWordCompletion()
    }

    private fun onAnswerSlotClicked(slotIndex: Int) {
        if (lockedSlotIndices.contains(slotIndex)) return
        val sourceIndex = slotSourcePoolIndex[slotIndex]
        if (sourceIndex == -1) return

        val slotView = answerSlots[slotIndex]
        slotView.text = ""
        slotView.background = createEmptySlotDrawable()
        slotSourcePoolIndex[slotIndex] = -1

        if (sourceIndex in poolButtons.indices) {
            poolButtons[sourceIndex].isEnabled = true
            poolButtons[sourceIndex].alpha = 1.0f
        }
        tvFeedback.visibility = View.GONE
    }

    private fun clearUnlockedSlots() {
        for (i in answerSlots.indices) {
            if (!lockedSlotIndices.contains(i) && slotSourcePoolIndex[i] != -1) {
                onAnswerSlotClicked(i)
            }
        }
    }

    private fun shufflePoolLetters() {
        val availableIndices = poolButtons.indices.filter { poolButtons[it].isEnabled }
        val availableChars = availableIndices.map { poolLetters[it] }.shuffled()
        availableIndices.forEachIndexed { idx, poolIdx ->
            poolLetters[poolIdx] = availableChars[idx]
            poolButtons[poolIdx].text = availableChars[idx].toString()
        }
    }

    private fun useHint() {
        val hintCost = 25
        if (coins < hintCost) {
            Toast.makeText(this, "Koin tidak cukup! Tonton video singkat untuk +50 koin.", Toast.LENGTH_SHORT).show()
            return
        }

        val targetWord = currentPuzzle.word
        val candidateSlot = answerSlots.indices.firstOrNull { idx ->
            !lockedSlotIndices.contains(idx) && answerSlots[idx].text.toString() != targetWord[idx].toString()
        } ?: return

        if (slotSourcePoolIndex[candidateSlot] != -1) {
            onAnswerSlotClicked(candidateSlot)
        }

        val neededChar = targetWord[candidateSlot]
        val matchingPoolIdx = poolButtons.indices.firstOrNull { idx ->
            poolButtons[idx].isEnabled && poolLetters[idx] == neededChar
        }

        if (matchingPoolIdx != null) {
            coins -= hintCost
            updateHeaderUI()
            saveProgress()

            lockedSlotIndices.add(candidateSlot)
            answerSlots[candidateSlot].text = neededChar.toString()
            answerSlots[candidateSlot].setTextColor(Color.WHITE)
            answerSlots[candidateSlot].background = ContextCompat.getDrawable(this, R.drawable.bg_tile_hint)
            slotSourcePoolIndex[candidateSlot] = matchingPoolIdx

            poolButtons[matchingPoolIdx].isEnabled = false
            poolButtons[matchingPoolIdx].alpha = 0.25f

            checkWordCompletion()
        }
    }

    private fun checkWordCompletion() {
        if (answerSlots.any { it.text.isEmpty() }) return

        val guessedWord = answerSlots.joinToString("") { it.text.toString() }
        if (guessedWord.equals(currentPuzzle.word, ignoreCase = true)) {
            val isFirstCompletion = currentLevelIndex >= maxUnlockedLevel
            val rewardCoins = if (isFirstCompletion) 20 else 5
            val solvedWord = currentPuzzle.word.uppercase()

            coins += rewardCoins
            currentLevelIndex++
            if (currentLevelIndex > maxUnlockedLevel) {
                maxUnlockedLevel = currentLevelIndex
            }
            saveProgress()
            updateHeaderUI()

            showVictoryPopup(solvedWord, rewardCoins)
        } else {
            tvFeedback.visibility = View.VISIBLE
        }
    }

    private fun showVictoryPopup(solvedWord: String, rewardCoins: Int) {
        victoryWordContainer.removeAllViews()
        val availableWidth = resources.displayMetrics.widthPixels - dpToPx(88)
        val marginPx = dpToPx(2)
        val tileSize = ((availableWidth - (solvedWord.length * marginPx * 2)) / solvedWord.length)
            .coerceAtMost(dpToPx(42))
            .coerceAtLeast(dpToPx(22))

        for (ch in solvedWord) {
            val tile = TextView(this).apply {
                layoutParams = LinearLayout.LayoutParams(tileSize, tileSize).apply {
                    setMargins(marginPx, 0, marginPx, 0)
                }
                gravity = Gravity.CENTER
                text = ch.toString()
                textSize = if (solvedWord.length >= 10) 13f else 18f
                setTypeface(null, Typeface.BOLD)
                setTextColor(Color.parseColor("#4E2A00"))
                background = ContextCompat.getDrawable(this@MainActivity, R.drawable.bg_tile_answer)
            }
            victoryWordContainer.addView(tile)
        }

        tvVictoryReward.text = "+$rewardCoins KOIN"
        victoryOverlay.visibility = View.VISIBLE

        victoryCardWrapper.scaleX = 0.75f
        victoryCardWrapper.scaleY = 0.75f
        victoryCardWrapper.alpha = 0f

        val animX = ObjectAnimator.ofFloat(victoryCardWrapper, View.SCALE_X, 0.75f, 1.0f)
        val animY = ObjectAnimator.ofFloat(victoryCardWrapper, View.SCALE_Y, 0.75f, 1.0f)
        val animA = ObjectAnimator.ofFloat(victoryCardWrapper, View.ALPHA, 0f, 1.0f)
        AnimatorSet().apply {
            playTogether(animX, animY, animA)
            duration = 240
            interpolator = OvershootInterpolator(1.15f)
            start()
        }
    }

    private fun dpToPx(dp: Int): Int = (dp * resources.displayMetrics.density).toInt()

    private fun loadBannerAd() {
        val bannerId = getString(R.string.admob_banner_id).trim()
        if (bannerId.isEmpty()) return

        bannerAdView?.destroy()
        val adView = AdView(this)
        adView.adUnitId = bannerId

        val containerWidthPx = if (adViewContainer.width > 0) {
            adViewContainer.width
        } else {
            resources.displayMetrics.widthPixels - dpToPx(24)
        }
        val adWidthDp = (containerWidthPx / resources.displayMetrics.density).toInt().coerceAtLeast(320)
        adView.setAdSize(AdSize.getCurrentOrientationAnchoredAdaptiveBannerAdSize(this, adWidthDp))

        adView.adListener = object : AdListener() {
            override fun onAdLoaded() {
                adViewContainer.removeAllViews()
                adViewContainer.addView(adView)
            }

            override fun onAdFailedToLoad(error: LoadAdError) {
                adRetryHandler.removeCallbacksAndMessages(null)
                adRetryHandler.postDelayed({
                    if (!isFinishing && !isDestroyed) loadBannerAd()
                }, 25_000L)
            }
        }

        bannerAdView = adView
        adView.loadAd(AdRequest.Builder().build())
    }

    private fun loadRewardedAd() {
        RewardedAd.load(this, getString(R.string.admob_rewarded_id).trim(), AdRequest.Builder().build(),
            object : RewardedAdLoadCallback() {
                override fun onAdLoaded(ad: RewardedAd) { rewardedAd = ad }
                override fun onAdFailedToLoad(error: LoadAdError) { rewardedAd = null }
            })
    }

    private fun showRewardedAd() {
        val ad = rewardedAd
        if (ad == null) {
            Toast.makeText(this, "Video hadiah sedang disiapkan, coba sebentar lagi.", Toast.LENGTH_SHORT).show()
            loadRewardedAd()
            return
        }
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() { rewardedAd = null; loadRewardedAd() }
            override fun onAdFailedToShowFullScreenContent(error: AdError) { rewardedAd = null; loadRewardedAd() }
        }
        ad.show(this) {
            coins += 50
            updateHeaderUI()
            saveProgress()
            Toast.makeText(this, "Selamat! Kamu mendapatkan +50 Koin.", Toast.LENGTH_SHORT).show()
        }
    }

    private fun loadInterstitialAd() {
        InterstitialAd.load(this, getString(R.string.admob_interstitial_id).trim(), AdRequest.Builder().build(),
            object : InterstitialAdLoadCallback() {
                override fun onAdLoaded(ad: InterstitialAd) { interstitialAd = ad }
                override fun onAdFailedToLoad(error: LoadAdError) { interstitialAd = null }
            })
    }

    private fun showInterstitialThenNextLevel() {
        val ad = interstitialAd
        if (ad == null) {
            loadInterstitialAd()
            loadLevel(currentLevelIndex)
            return
        }
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() { interstitialAd = null; loadInterstitialAd(); loadLevel(currentLevelIndex) }
            override fun onAdFailedToShowFullScreenContent(error: AdError) { interstitialAd = null; loadInterstitialAd(); loadLevel(currentLevelIndex) }
        }
        ad.show(this)
    }

    override fun onDestroy() {
        adRetryHandler.removeCallbacksAndMessages(null)
        bannerAdView?.destroy()
        super.onDestroy()
    }
}