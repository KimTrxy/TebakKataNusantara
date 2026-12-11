package com.tebakkata.nusantara

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.GridLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.RelativeLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import com.google.android.gms.ads.AdError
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
import com.google.android.material.button.MaterialButton
import kotlin.random.Random

class MainActivity : AppCompatActivity() {

    private lateinit var layoutHome: LinearLayout
    private lateinit var layoutGame: LinearLayout
    private lateinit var homeHeader: RelativeLayout
    private lateinit var gameHeader: RelativeLayout
    private lateinit var tvHomeCoins: TextView
    private lateinit var tvHomeProgress: TextView
    private lateinit var progressLevels: ProgressBar
    private lateinit var btnPlayContinue: MaterialButton
    private lateinit var levelGrid: GridLayout

    private lateinit var tvLevel: TextView
    private lateinit var tvCoins: TextView
    private lateinit var tvCategory: TextView
    private lateinit var tvClue: TextView
    private lateinit var tvFeedback: TextView
    private lateinit var answerContainer: LinearLayout
    private lateinit var poolRow1: LinearLayout
    private lateinit var poolRow2: LinearLayout
    private lateinit var adViewContainer: FrameLayout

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

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.statusBarColor = Color.parseColor("#1565C0")
        WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightStatusBars = false

        setContentView(R.layout.activity_main)

        bindViews()
        applySafeSystemInsets()
        loadProgress()

        MobileAds.initialize(this) {
            loadBannerAd()
            loadRewardedAd()
            loadInterstitialAd()
        }

        setupButtons()
        setupBackNavigation()
        loadLevel(currentLevelIndex)
    }

    private fun bindViews() {
        layoutHome = findViewById(R.id.layoutHome)
        layoutGame = findViewById(R.id.layoutGame)
        homeHeader = findViewById(R.id.homeHeader)
        gameHeader = findViewById(R.id.gameHeader)
        tvHomeCoins = findViewById(R.id.tvHomeCoins)
        tvHomeProgress = findViewById(R.id.tvHomeProgress)
        progressLevels = findViewById(R.id.progressLevels)
        btnPlayContinue = findViewById(R.id.btnPlayContinue)
        levelGrid = findViewById(R.id.levelGrid)

        tvLevel = findViewById(R.id.tvLevel)
        tvCoins = findViewById(R.id.tvCoins)
        tvCategory = findViewById(R.id.tvCategory)
        tvClue = findViewById(R.id.tvClue)
        tvFeedback = findViewById(R.id.tvFeedback)
        answerContainer = findViewById(R.id.answerContainer)
        poolRow1 = findViewById(R.id.poolRow1)
        poolRow2 = findViewById(R.id.poolRow2)
        adViewContainer = findViewById(R.id.adViewContainer)
    }

    private fun applySafeSystemInsets() {
        val rootView = findViewById<LinearLayout>(R.id.rootLayout)
        ViewCompat.setOnApplyWindowInsetsListener(rootView) { _, windowInsets ->
            val insets = windowInsets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
            )
            val extraTop = dpToPx(10)
            val bottomPad = dpToPx(12)
            val sidePad = dpToPx(14)

            homeHeader.setPadding(sidePad, insets.top + extraTop, sidePad, bottomPad)
            gameHeader.setPadding(sidePad, insets.top + extraTop, sidePad, bottomPad)
            adViewContainer.setPadding(0, 0, 0, insets.bottom)

            WindowInsetsCompat.CONSUMED
        }
    }

    private fun setupButtons() {
        findViewById<MaterialButton>(R.id.btnHome).setOnClickListener {
            showHomeScreen()
        }
        btnPlayContinue.setOnClickListener {
            val targetIdx = maxUnlockedLevel.coerceAtMost(WordBank.puzzles.size - 1)
            showGameScreen(targetIdx)
        }
        findViewById<MaterialButton>(R.id.btnClear).setOnClickListener { clearUnlockedSlots() }
        findViewById<MaterialButton>(R.id.btnShuffle).setOnClickListener { shufflePoolLetters() }
        findViewById<MaterialButton>(R.id.btnHint).setOnClickListener { useHint() }
        findViewById<MaterialButton>(R.id.btnWatchAd).setOnClickListener { showRewardedAd() }
    }

    private fun setupBackNavigation() {
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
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
        btnPlayContinue.text = "LANJUTKAN LEVEL $activeLevelNumber"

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
                layoutParams = LinearLayout.LayoutParams(dpToPx(16), dpToPx(16)).apply {
                    topMargin = dpToPx(2)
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
    }

    private fun loadLevel(index: Int) {
        currentPuzzle = WordBank.puzzles[index % WordBank.puzzles.size]
        updateHeaderUI()
        tvCategory.text = "KATEGORI: ${currentPuzzle.category}"
        tvClue.text = currentPuzzle.clue
        tvFeedback.text = "Ketuk huruf di bawah untuk menyusun jawaban"
        tvFeedback.setTextColor(Color.parseColor("#546E7A"))

        lockedSlotIndices.clear()
        buildAnswerSlots(currentPuzzle.word.length)
        buildLetterPool(currentPuzzle.word)
    }

    private fun createEmptySlotDrawable(boxSizePx: Int): GradientDrawable {
        val radius = (boxSizePx * 0.24f).coerceAtLeast(dpToPx(6).toFloat())
        return GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = radius
            setColor(Color.parseColor("#FFFBF2"))
            setStroke(dpToPx(2), Color.parseColor("#D4B483"), dpToPx(5).toFloat(), dpToPx(3).toFloat())
        }
    }

    private fun buildAnswerSlots(wordLength: Int) {
        answerContainer.removeAllViews()
        answerSlots.clear()
        slotSourcePoolIndex.clear()

        val screenWidth = resources.displayMetrics.widthPixels - dpToPx(28)
        val marginPx = if (wordLength >= 10) dpToPx(2) else dpToPx(4)
        val maxBoxSize = dpToPx(48)
        val calculatedSize = ((screenWidth - (wordLength * marginPx * 2)) / wordLength)
            .coerceAtMost(maxBoxSize)
            .coerceAtLeast(dpToPx(24))

        for (i in 0 until wordLength) {
            val slot = TextView(this).apply {
                layoutParams = LinearLayout.LayoutParams(calculatedSize, calculatedSize).apply {
                    setMargins(marginPx, 0, marginPx, 0)
                }
                gravity = Gravity.CENTER
                text = ""
                textSize = when {
                    wordLength >= 11 -> 14f
                    wordLength >= 9 -> 16f
                    else -> 20f
                }
                setTypeface(null, Typeface.BOLD)
                setTextColor(Color.parseColor("#4E2A00"))
                background = createEmptySlotDrawable(calculatedSize)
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

        val screenWidth = resources.displayMetrics.widthPixels - dpToPx(28)
        val marginPx = dpToPx(4)
        val tileSize = ((screenWidth - (columns * marginPx * 2)) / columns)
            .coerceAtMost(dpToPx(56))
            .coerceAtLeast(dpToPx(42))

        for (i in 0 until totalPoolSize) {
            val tile = TextView(this).apply {
                layoutParams = LinearLayout.LayoutParams(tileSize, tileSize).apply {
                    setMargins(marginPx, 0, marginPx, 0)
                }
                gravity = Gravity.CENTER
                text = poolLetters[i].toString()
                textSize = 21f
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
        slotView.background = createEmptySlotDrawable(slotView.layoutParams.width)
        slotSourcePoolIndex[slotIndex] = -1

        if (sourceIndex in poolButtons.indices) {
            poolButtons[sourceIndex].isEnabled = true
            poolButtons[sourceIndex].alpha = 1.0f
        }
        tvFeedback.text = "Ketuk huruf di bawah untuk menyusun jawaban"
        tvFeedback.setTextColor(Color.parseColor("#546E7A"))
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
            coins += rewardCoins
            currentLevelIndex++
            if (currentLevelIndex > maxUnlockedLevel) {
                maxUnlockedLevel = currentLevelIndex
            }
            saveProgress()
            updateHeaderUI()

            AlertDialog.Builder(this)
                .setTitle("Jawaban Benar!")
                .setMessage("Kata yang tepat: ${currentPuzzle.word}\n\nKamu mendapatkan +$rewardCoins Koin!")
                .setCancelable(false)
                .setPositiveButton("Level Berikutnya") { _, _ ->
                    if (currentLevelIndex % 5 == 0) showInterstitialThenNextLevel() else loadLevel(currentLevelIndex)
                }
                .setNeutralButton("Menu Home") { _, _ ->
                    showHomeScreen()
                }
                .show()
        } else {
            tvFeedback.text = "Belum tepat, ketuk kotak jawaban untuk memperbaiki!"
            tvFeedback.setTextColor(Color.parseColor("#D32F2F"))
        }
    }

    private fun dpToPx(dp: Int): Int = (dp * resources.displayMetrics.density).toInt()

    private fun loadBannerAd() {
        val adView = AdView(this)
        adView.adUnitId = getString(R.string.admob_banner_id)
        val displayMetrics = resources.displayMetrics
        val adWidth = (displayMetrics.widthPixels / displayMetrics.density).toInt()
        adView.setAdSize(AdSize.getCurrentOrientationAnchoredAdaptiveBannerAdSize(this, adWidth))
        adViewContainer.removeAllViews()
        adViewContainer.addView(adView)
        bannerAdView = adView
        adView.loadAd(AdRequest.Builder().build())
    }

    private fun loadRewardedAd() {
        RewardedAd.load(this, getString(R.string.admob_rewarded_id), AdRequest.Builder().build(),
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
        InterstitialAd.load(this, getString(R.string.admob_interstitial_id), AdRequest.Builder().build(),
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
        bannerAdView?.destroy()
        super.onDestroy()
    }
}