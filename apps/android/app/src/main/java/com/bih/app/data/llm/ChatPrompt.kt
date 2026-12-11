package com.bih.app.data.llm

// The exact words handed to each on-device brain, built here so a unit
// test can see them. Qwen3 4B's file already carries LiteRT-LM's ChatML
// template. That template only skips thinking when enable_thinking is
// false, and then it writes an empty <think> block before the answer.
// We pass the same shape ourselves, and we default thinking to off, so a
// greeting is not spent on a hidden reasoning pass.
internal object ChatPrompt {

    /**
     * Jinja template for Qwen3. Same ChatML as the LiteRT-LM 0.18.1 Qwen3
     * template: a system turn, then user and assistant turns. Thinking
     * stays off unless enable_thinking is explicitly true. An empty
     * message list does not read messages[0] (that read fails on this
     * runtime when the preface is empty).
     */
    const val QWEN_TEMPLATE =
        "{%- macro format_content(content) -%}" +
            "{%- for item in content -%}" +
            "{%- if item['type'] == 'text' -%}" +
            "{{- item['text'] -}}" +
            "{%- endif -%}" +
            "{%- endfor -%}" +
            "{%- endmacro -%}" +
            "{%- if messages -%}" +
            "{%- set loop_messages = messages[1:] if messages[0]['role'] == 'system' else messages -%}" +
            "{%- if messages[0]['role'] == 'system' -%}" +
            "{{- '<|im_start|>system\\n' + format_content(messages[0]['content']) + '<|im_end|>\\n' -}}" +
            "{%- endif -%}" +
            "{%- for message in loop_messages -%}" +
            "{%- if message['role'] == 'user' or message['role'] == 'assistant' or message['role'] == 'system' -%}" +
            "{{- '<|im_start|>' + message['role'] + '\\n' + format_content(message['content']) + '<|im_end|>\\n' -}}" +
            "{%- endif -%}" +
            "{%- endfor -%}" +
            "{%- endif -%}" +
            "{%- if add_generation_prompt -%}" +
            "{{- '<|im_start|>assistant\\n' -}}" +
            "{%- if not enable_thinking | default(false) -%}" +
            "{{- '<think>\\n\\n</think>\\n\\n' -}}" +
            "{%- endif -%}" +
            "{%- endif -%}"

    /** Null means the file's own template is used. Only Qwen3 is overridden. */
    fun templateFor(modelId: String): String? =
        if (modelId == "qwen3-4b") QWEN_TEMPLATE else null

    /**
     * The prompt string for [modelId]. [history] is already cleaned
     * (see [LocalLlm.turnsForModel]). Nothing from notes, reminders, or
     * routines is added here.
     */
    fun render(
        modelId: String,
        system: String,
        history: List<Pair<String, String>>,
        userMessage: String,
    ): String {
        val turns = buildList {
            add("system" to system)
            for ((role, text) in history) {
                when (role) {
                    "user" -> add("user" to text)
                    "assistant", "model" -> add("assistant" to text)
                }
            }
            add("user" to userMessage.trim())
        }
        return when (modelId) {
            "gemma3-1b", "gemma3-2b" -> gemma(turns)
            else -> chatMl(turns, closeThinking = modelId == "qwen3-4b")
        }
    }

    private fun chatMl(turns: List<Pair<String, String>>, closeThinking: Boolean): String {
        val b = StringBuilder()
        for ((role, text) in turns) {
            b.append("<|im_start|>").append(role).append('\n')
            b.append(text).append("<|im_end|>\n")
        }
        b.append("<|im_start|>assistant\n")
        if (closeThinking) b.append("<think>\n\n</think>\n\n")
        return b.toString()
    }

    private fun gemma(turns: List<Pair<String, String>>): String {
        val b = StringBuilder()
        for ((role, text) in turns) {
            val name = if (role == "assistant") "model" else role
            b.append("<start_of_turn>").append(name).append('\n')
            b.append(text).append("<end_of_turn>\n")
        }
        b.append("<start_of_turn>model\n")
        return b.toString()
    }
}
