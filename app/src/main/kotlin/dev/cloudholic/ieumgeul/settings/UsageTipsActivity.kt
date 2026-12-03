package dev.cloudholic.ieumgeul.settings

import android.os.Bundle
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import dev.cloudholic.ieumgeul.databinding.ActivityUsageTipsBinding

/** Gesture and input guide shown from the quick menu and the menu key left flick. */
class UsageTipsActivity : AppCompatActivity() {

    private lateinit var binding: ActivityUsageTipsBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        enableEdgeToEdge()
        binding = ActivityUsageTipsBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.root.padForSystemBarsAndIme()
        binding.tipsToolbar.setNavigationOnClickListener { finish() }
    }
}