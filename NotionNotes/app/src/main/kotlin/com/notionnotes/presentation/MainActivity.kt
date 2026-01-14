package com.notionnotes.presentation

import android.content.Intent
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.widget.Toast
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.notionnotes.R
import com.notionnotes.data.model.SaveState
import com.notionnotes.data.repository.ConfigurationRepository
import com.notionnotes.data.repository.NotionRepository
import com.notionnotes.data.storage.SecureStorage
import com.notionnotes.databinding.ActivityMainBinding
import com.notionnotes.presentation.viewmodel.NoteViewModel
import com.notionnotes.util.NetworkMonitor
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var networkMonitor: NetworkMonitor
    private lateinit var secureStorage: SecureStorage
    private lateinit var configRepository: ConfigurationRepository
    private lateinit var notionRepository: NotionRepository

    private val viewModel: NoteViewModel by viewModels {
        object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return NoteViewModel(configRepository, notionRepository, networkMonitor) as T
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        // Initialize dependencies
        networkMonitor = NetworkMonitor(applicationContext)
        secureStorage = SecureStorage(applicationContext)
        configRepository = ConfigurationRepository(secureStorage)
        notionRepository = NotionRepository()
        
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        
        setSupportActionBar(binding.toolbar)
        
        setupViews()
        observeViewModel()
        
        // Auto-redirect to configuration if not set up
        checkAndRedirectToConfiguration()
    }
    
    private fun checkAndRedirectToConfiguration() {
        if (!configRepository.isConfigComplete()) {
            startActivity(Intent(this, ConfigurationActivity::class.java))
        }
    }

    private var saveMenuItem: MenuItem? = null

    private fun setupViews() {
        // Note input text watcher
        binding.noteInput.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                viewModel.updateNoteText(s?.toString() ?: "")
            }
        })
    }

    private fun observeViewModel() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                // Observe save button enabled state
                launch {
                    viewModel.isSaveEnabled.collect { enabled ->
                        saveMenuItem?.isEnabled = enabled
                    }
                }

                // Observe online status
                launch {
                    viewModel.isOnline.collect { online ->
                        binding.offlineBanner.visibility = if (online) View.GONE else View.VISIBLE
                    }
                }

                // Observe configuration state
                launch {
                    viewModel.configurationState.collect { config ->
                        binding.configBanner.visibility = 
                            if (config.isConfigComplete) View.GONE else View.VISIBLE
                    }
                }

                // Observe save state
                launch {
                    viewModel.saveState.collect { state ->
                        handleSaveState(state)
                    }
                }

                // Observe note text (for clearing after success)
                launch {
                    viewModel.noteText.collect { text ->
                        if (binding.noteInput.text.toString() != text) {
                            binding.noteInput.setText(text)
                        }
                    }
                }
            }
        }
    }

    private fun handleSaveState(state: SaveState) {
        when (state) {
            is SaveState.Idle -> {
                binding.loadingIndicator.visibility = View.GONE
                saveMenuItem?.isVisible = true
            }
            is SaveState.Loading -> {
                binding.loadingIndicator.visibility = View.VISIBLE
                saveMenuItem?.isVisible = false
            }
            is SaveState.Success -> {
                binding.loadingIndicator.visibility = View.GONE
                saveMenuItem?.isVisible = true
                Toast.makeText(this, R.string.msg_save_success, Toast.LENGTH_SHORT).show()
                viewModel.resetSaveState()
            }
            is SaveState.Error -> {
                binding.loadingIndicator.visibility = View.GONE
                saveMenuItem?.isVisible = true
                Toast.makeText(this, state.message, Toast.LENGTH_LONG).show()
                viewModel.resetSaveState()
            }
        }
    }

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        menuInflater.inflate(R.menu.menu_main, menu)
        saveMenuItem = menu.findItem(R.id.action_save)
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        return when (item.itemId) {
            R.id.action_save -> {
                viewModel.saveNote()
                true
            }
            R.id.action_settings -> {
                startActivity(Intent(this, ConfigurationActivity::class.java))
                true
            }
            else -> super.onOptionsItemSelected(item)
        }
    }

    override fun onResume() {
        super.onResume()
        // Reload config in case it changed in ConfigurationActivity
        configRepository.loadConfig()
    }

    override fun onDestroy() {
        super.onDestroy()
        networkMonitor.unregister()
    }
}
