package com.notionnotes.presentation

import android.os.Bundle
import android.view.View
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.RadioButton
import android.widget.Toast
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.notionnotes.R
import com.notionnotes.data.model.*
import com.notionnotes.data.repository.ConfigurationRepository
import com.notionnotes.data.repository.NotionRepository
import com.notionnotes.data.storage.SecureStorage
import com.notionnotes.databinding.ActivityConfigurationBinding
import com.notionnotes.presentation.viewmodel.ConfigViewModel
import com.notionnotes.presentation.viewmodel.TokenState
import kotlinx.coroutines.launch

class ConfigurationActivity : AppCompatActivity() {

    private lateinit var binding: ActivityConfigurationBinding
    private lateinit var secureStorage: SecureStorage
    private lateinit var configRepository: ConfigurationRepository
    private lateinit var notionRepository: NotionRepository

    private val viewModel: ConfigViewModel by viewModels {
        object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return ConfigViewModel(configRepository, notionRepository) as T
            }
        }
    }

    private var databases: List<NotionDatabase> = emptyList()
    private var templates: List<NotionTemplate> = emptyList()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        // Initialize dependencies
        secureStorage = SecureStorage(applicationContext)
        configRepository = ConfigurationRepository(secureStorage)
        notionRepository = NotionRepository()
        
        binding = ActivityConfigurationBinding.inflate(layoutInflater)
        setContentView(binding.root)
        
        setupToolbar()
        setupViews()
        observeViewModel()
    }

    private fun setupToolbar() {
        binding.toolbar.setNavigationOnClickListener {
            finish()
        }
    }

    private fun setupViews() {
        // Connect/Disconnect button
        binding.connectButton.setOnClickListener {
            val config = viewModel.configurationState.value
            if (config.isConnected) {
                viewModel.disconnect()
            } else {
                connectWithToken()
            }
        }

        // Database spinner selection
        binding.databaseSpinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                if (position >= 0 && position < databases.size) {
                    viewModel.selectDatabase(databases[position])
                }
            }
            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }

        // Template radio group
        binding.templateRadioGroup.setOnCheckedChangeListener { _, checkedId ->
            when (checkedId) {
                R.id.radioDefault -> viewModel.selectTemplate(TemplateConfig(TemplateType.DEFAULT))
                R.id.radioNone -> viewModel.selectTemplate(TemplateConfig(TemplateType.NONE))
            }
        }
    }

    private fun connectWithToken() {
        val token = binding.tokenInput.text?.toString()?.trim() ?: ""
        if (token.isEmpty()) {
            binding.tokenInputLayout.error = getString(R.string.error_invalid_token)
            return
        }
        binding.tokenInputLayout.error = null
        viewModel.connectWithToken(token)
    }

    private fun observeViewModel() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                // Observe configuration state
                launch {
                    viewModel.configurationState.collect { config ->
                        updateConnectionUI(config)
                        updateSummary(config)
                    }
                }

                // Observe token validation state
                launch {
                    viewModel.tokenState.collect { state ->
                        handleTokenState(state)
                    }
                }

                // Observe databases state
                launch {
                    viewModel.databasesState.collect { state ->
                        handleDatabasesState(state)
                    }
                }

                // Observe templates state
                launch {
                    viewModel.templatesState.collect { state ->
                        handleTemplatesState(state)
                    }
                }
            }
        }
    }

    private fun updateConnectionUI(config: ConfigurationState) {
        if (config.isConnected) {
            binding.connectionStatus.text = getString(R.string.label_connected, config.workspaceName ?: "Notion")
            binding.connectButton.text = getString(R.string.btn_disconnect)
            binding.tokenInputLayout.visibility = View.GONE
            binding.tokenHelpText.visibility = View.GONE
            binding.databaseSection.visibility = View.VISIBLE
            
            // Fetch databases if connected and not already loaded
            if (databases.isEmpty()) {
                viewModel.fetchDatabases()
            }
        } else {
            binding.connectionStatus.text = getString(R.string.label_not_connected)
            binding.connectButton.text = getString(R.string.btn_connect)
            binding.tokenInputLayout.visibility = View.VISIBLE
            binding.tokenHelpText.visibility = View.VISIBLE
            binding.tokenInput.text?.clear()
            binding.databaseSection.visibility = View.GONE
            binding.templateSection.visibility = View.GONE
            binding.summarySection.visibility = View.GONE
        }
    }

    private fun updateSummary(config: ConfigurationState) {
        if (config.selectedDatabase != null) {
            binding.summarySection.visibility = View.VISIBLE
            val templateText = when (config.selectedTemplate?.type) {
                TemplateType.DEFAULT -> getString(R.string.label_template_default)
                TemplateType.SPECIFIC -> config.selectedTemplate.templateName ?: "Specific template"
                TemplateType.NONE -> getString(R.string.label_template_none)
                null -> "Not selected"
            }
            binding.summaryText.text = "Database: ${config.selectedDatabase.databaseName}\nTemplate: $templateText"
        } else {
            binding.summarySection.visibility = View.GONE
        }
    }

    private fun handleTokenState(state: TokenState) {
        when (state) {
            is TokenState.Loading -> {
                binding.connectButton.isEnabled = false
                binding.connectButton.text = getString(R.string.msg_validating_token)
            }
            is TokenState.Success -> {
                binding.connectButton.isEnabled = true
                viewModel.resetTokenState()
            }
            is TokenState.Error -> {
                binding.connectButton.isEnabled = true
                binding.connectButton.text = getString(R.string.btn_connect)
                binding.tokenInputLayout.error = state.message
                viewModel.resetTokenState()
            }
            is TokenState.Idle -> {
                binding.connectButton.isEnabled = true
            }
        }
    }

    private fun handleDatabasesState(state: DatabasesState) {
        when (state) {
            is DatabasesState.Loading -> {
                binding.databaseLoading.visibility = View.VISIBLE
                binding.databaseSpinner.visibility = View.GONE
            }
            is DatabasesState.Success -> {
                binding.databaseLoading.visibility = View.GONE
                binding.databaseSpinner.visibility = View.VISIBLE
                databases = state.databases
                populateDatabaseSpinner(state.databases)
            }
            is DatabasesState.Error -> {
                binding.databaseLoading.visibility = View.GONE
                binding.databaseSpinner.visibility = View.VISIBLE
                Toast.makeText(this, state.message, Toast.LENGTH_LONG).show()
            }
            is DatabasesState.Idle -> {
                binding.databaseLoading.visibility = View.GONE
            }
        }
    }

    private fun handleTemplatesState(state: TemplatesState) {
        when (state) {
            is TemplatesState.Loading -> {
                binding.templateSection.visibility = View.VISIBLE
                binding.templateLoading.visibility = View.VISIBLE
            }
            is TemplatesState.Success -> {
                binding.templateLoading.visibility = View.GONE
                binding.templateSection.visibility = View.VISIBLE
                templates = state.templates
                populateTemplates(state.templates)
            }
            is TemplatesState.Error -> {
                binding.templateLoading.visibility = View.GONE
                binding.templateSection.visibility = View.VISIBLE
            }
            is TemplatesState.Idle -> {
                binding.templateLoading.visibility = View.GONE
            }
        }
    }

    private fun populateDatabaseSpinner(databases: List<NotionDatabase>) {
        val names = databases.map { it.displayName }
        val adapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, names)
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        binding.databaseSpinner.adapter = adapter

        // Select current database if configured
        val currentConfig = viewModel.configurationState.value
        currentConfig.selectedDatabase?.let { selected ->
            val index = databases.indexOfFirst { it.id == selected.databaseId }
            if (index >= 0) {
                binding.databaseSpinner.setSelection(index)
            }
        }
    }

    private fun populateTemplates(templates: List<NotionTemplate>) {
        // Clear dynamic templates
        binding.specificTemplatesContainer.removeAllViews()

        // Add specific templates as radio buttons
        templates.forEach { template ->
            val radioButton = RadioButton(this).apply {
                id = View.generateViewId()
                text = template.name
                setTextColor(getColor(R.color.text_primary))
                setOnClickListener {
                    // Uncheck other radio buttons in the main group
                    binding.radioDefault.isChecked = false
                    binding.radioNone.isChecked = false
                    viewModel.selectTemplate(
                        TemplateConfig(
                            type = TemplateType.SPECIFIC,
                            templateId = template.id,
                            templateName = template.name
                        )
                    )
                }
            }
            binding.specificTemplatesContainer.addView(radioButton)
        }

        // Select current template
        val currentConfig = viewModel.configurationState.value
        when (currentConfig.selectedTemplate?.type) {
            TemplateType.DEFAULT -> binding.radioDefault.isChecked = true
            TemplateType.NONE -> binding.radioNone.isChecked = true
            TemplateType.SPECIFIC -> {
                // Find and check the specific template radio button
                for (i in 0 until binding.specificTemplatesContainer.childCount) {
                    val child = binding.specificTemplatesContainer.getChildAt(i)
                    if (child is RadioButton && 
                        templates.getOrNull(i)?.id == currentConfig.selectedTemplate.templateId) {
                        child.isChecked = true
                        break
                    }
                }
            }
            null -> binding.radioDefault.isChecked = true
        }
    }
}
