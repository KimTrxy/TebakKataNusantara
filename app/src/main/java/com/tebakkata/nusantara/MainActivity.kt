package com.tebakkata.nusantara

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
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
        setContentView(R.layout.activity_main)

        bindViews()
        loadProgress()

        MobileAds.initialize(this) {
            loadBannerAd()
            loadRewardedAd()
            loadInterstitialAd()
        }

        setupButtons()
        loadLevel(currentLevelIndex)
    }

    private fun bindViews() {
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

    private fun setupButtons() {
        findViewById<MaterialButton>(R.id.btnClear).setOnClickListener { clearUnlockedSlots() }
        findViewById<MaterialButton>(R.id.btnShuffle).setOnClickListener { shufflePoolLetters() }
        findViewById<MaterialButton>(R.id.btnHint).setOnClickListener { useHint() }
        findViewById<MaterialButton>(R.id.btnWatchAd).setOnClickListener { showRewardedAd() }
    }

    private fun loadProgress() {
        val prefs = getSharedPreferences("tebak_kata_prefs", Context.MODE_PRIVATE)
        currentLevelIndex = prefs.getInt("level_index", 0)
        coins = prefs.getInt("coins", 100)
        updateHeaderUI()
    }

    private fun saveProgress() {
        getSharedPreferences("tebak_kata_prefs", Context.MODE_PRIVATE).edit()
            .putInt("level_index", currentLevelIndex)
            .putInt("coins", coins)
            .apply()
    }

    private fun updateHeaderUI() {
        tvLevel.text = "Level ${currentLevelIndex + 1}"
        tvCoins.text = "Koin: $coins"
    }

    private fun loadLevel(index: Int) {
        currentPuzzle = WordBank.puzzles[index % WordBank.puzzles.size]
        updateHeaderUI()
        tvCategory.text = "KATEGORI: ${currentPuzzle.category}"
        tvClue.text = currentPuzzle.clue
        tvFeedback.text = "Ketuk huruf di bawah untuk menyusun jawaban"
        tvFeedback.setTextColor(Color.parseColor("#64748B"))

        lockedSlotIndices.clear()
        buildAnswerSlots(currentPuzzle.word.length)
        buildLetterPool(currentPuzzle.word)
    }

    private fun buildAnswerSlots(wordLength: Int) {
        answerContainer.removeAllViews()
        answerSlots.clear()
        slotSourcePoolIndex.clear()

        val screenWidth = resources.displayMetrics.widthPixels - dpToPx(36)
        val marginPx = dpToPx(3)
        val maxBoxSize = dpToPx(44)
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
                textSize = if (wordLength > 9) 14f else 18f
                setTypeface(null, Typeface.BOLD)
                setTextColor(Color.parseColor("#0F172A"))
                background = createTileBackground(Color.parseColor("#FFFFFF"), Color.parseColor("#94A3B8"))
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

        val totalPoolSize = if (targetWord.length <= 8) 12 else 14
        val alphabet = "ABCDEFGHIJKLMNOPQRSTUVWXYZ"
        val letters = targetWord.toMutableList()
        while (letters.size < totalPoolSize) {
            letters.add(alphabet[Random.nextInt(alphabet.length)])
        }
        letters.shuffle()
        poolLetters.addAll(letters)

        val half = totalPoolSize / 2
        val tileSize = dpToPx(44)
        val marginPx = dpToPx(4)

        for (i in 0 until totalPoolSize) {
            val tile = TextView(this).apply {
                layoutParams = LinearLayout.LayoutParams(tileSize, tileSize).apply {
                    setMargins(marginPx, 0, marginPx, 0)
                }
                gravity = Gravity.CENTER
                text = poolLetters[i].toString()
                textSize = 18f
                setTypeface(null, Typeface.BOLD)
                setTextColor(Color.WHITE)
                background = createTileBackground(Color.parseColor("#1976D2"), Color.parseColor("#0D47A1"))
                setOnClickListener { onPoolLetterClicked(i) }
            }
            poolButtons.add(tile)
            if (i < half) poolRow1.addView(tile) else poolRow2.addView(tile)
        }
    }

    private fun onPoolLetterClicked(poolIndex: Int) {
        val poolBtn = poolButtons[poolIndex]
        if (!poolBtn.isEnabled) return

        val emptySlotIndex = answerSlots.indexOfFirst { it.text.isEmpty() }
        if (emptySlotIndex == -1) return

        answerSlots[emptySlotIndex].text = poolLetters[poolIndex].toString()
        answerSlots[emptySlotIndex].background = createTileBackground(Color.parseColor("#E3F2FD"), Color.parseColor("#1565C0"))
        slotSourcePoolIndex[emptySlotIndex] = poolIndex

        poolBtn.isEnabled = false
        poolBtn.alpha = 0.25f

        checkWordCompletion()
    }

    private fun onAnswerSlotClicked(slotIndex: Int) {
        if (lockedSlotIndices.contains(slotIndex)) return
        val sourceIndex = slotSourcePoolIndex[slotIndex]
        if (sourceIndex == -1) return

        answerSlots[slotIndex].text = ""
        answerSlots[slotIndex].background = createTileBackground(Color.parseColor("#FFFFFF"), Color.parseColor("#94A3B8"))
        slotSourcePoolIndex[slotIndex] = -1

        if (sourceIndex in poolButtons.indices) {
            poolButtons[sourceIndex].isEnabled = true
            poolButtons[sourceIndex].alpha = 1.0f
        }
        tvFeedback.text = "Susun huruf di bawah menjadi jawaban yang tepat"
        tvFeedback.setTextColor(Color.parseColor("#64748B"))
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
            answerSlots[candidateSlot].setTextColor(Color.parseColor("#1B5E20"))
            answerSlots[candidateSlot].background = createTileBackground(Color.parseColor("#C8E6C9"), Color.parseColor("#2E7D32"))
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
            val rewardCoins = 20
            coins += rewardCoins
            currentLevelIndex++
            saveProgress()
            updateHeaderUI()

            AlertDialog.Builder(this)
                .setTitle("Jawaban Benar!")
                .setMessage("Kata yang tepat: ${currentPuzzle.word}\n\nKamu mendapatkan +$rewardCoins Koin!")
                .setCancelable(false)
                .setPositiveButton("Level Berikutnya") { _, _ ->
                    if (currentLevelIndex % 5 == 0) showInterstitialThenNextLevel() else loadLevel(currentLevelIndex)
                }
                .show()
        } else {
            tvFeedback.text = "Belum tepat, ketuk kotak jawaban untuk memperbaiki!"
            tvFeedback.setTextColor(Color.parseColor("#DC2626"))
        }
    }

    private fun createTileBackground(fillColor: Int, strokeColor: Int): GradientDrawable {
        return GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dpToPx(8).toFloat()
            setColor(fillColor)
            setStroke(dpToPx(2), strokeColor)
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