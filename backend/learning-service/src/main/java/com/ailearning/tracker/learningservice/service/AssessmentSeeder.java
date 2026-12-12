package com.ailearning.tracker.learningservice.service;

import com.ailearning.tracker.learningservice.model.Assessment;
import com.ailearning.tracker.learningservice.model.AssessmentQuestion;
import com.ailearning.tracker.learningservice.model.LearningModule;
import com.ailearning.tracker.learningservice.repository.AssessmentQuestionRepository;
import com.ailearning.tracker.learningservice.repository.AssessmentRepository;
import com.ailearning.tracker.learningservice.repository.LearningModuleRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@Order(2)
public class AssessmentSeeder implements CommandLineRunner {

    private final LearningModuleRepository moduleRepository;
    private final AssessmentRepository assessmentRepository;
    private final AssessmentQuestionRepository questionRepository;
    private final ObjectMapper objectMapper;

    public AssessmentSeeder(
            LearningModuleRepository moduleRepository,
            AssessmentRepository assessmentRepository,
            AssessmentQuestionRepository questionRepository,
            ObjectMapper objectMapper) {
        this.moduleRepository = moduleRepository;
        this.assessmentRepository = assessmentRepository;
        this.questionRepository = questionRepository;
        this.objectMapper = objectMapper;
    }

    @Override
    public void run(String... args) throws Exception {
        if (assessmentRepository.count() > 0) {
            return;
        }
        List<LearningModule> modules = moduleRepository.findByActiveTrueOrderBySequenceOrderAsc();
        for (LearningModule module : modules) {
            if ("COMING_SOON".equalsIgnoreCase(module.getAccessType())) {
                continue;
            }
            seedAssessmentForModule(module);
        }
    }

    private void seedAssessmentForModule(LearningModule module) throws Exception {
        Assessment assessment = assessmentRepository.save(Assessment.builder()
                .module(module)
                .title(module.getTitle() + " Knowledge Assessment")
                .description("Evaluates conceptual clarity, terminology, and practical problem-solving for " + module.getTitle() + ".")
                .assessmentType("ADAPTIVE_MODULE_QUIZ")
                .passingPercentage(70)
                .timeLimitMinutes(15)
                .active(true)
                .build());

        int phase = module.getPhaseNumber() != null ? module.getPhaseNumber() : 1;
        switch (phase) {
            case 1 -> seedPhase1Questions(assessment, module);
            case 2 -> seedPhase2Questions(assessment, module);
            case 3 -> seedPhase3Questions(assessment, module);
            case 4 -> seedPhase4Questions(assessment, module);
            case 5 -> seedPhase5Questions(assessment, module);
            default -> seedPhase6Questions(assessment, module);
        }
    }

    private void seedPhase1Questions(Assessment assessment, LearningModule module) throws Exception {
        saveQ(assessment, "MCQ_SINGLE", "AI Basics", "ABSOLUTE_BEGINNER",
                "Which statement best describes Artificial Intelligence (AI) compared to Machine Learning (ML)?",
                List.of(
                        "AI is the broad field of creating smart systems, while ML is a subset where systems learn patterns from data.",
                        "Machine Learning is broader than AI and includes robotics hardware.",
                        "AI only means Generative AI chatbots like ChatGPT.",
                        "ML and AI cannot exist in the same software application."
                ),
                "AI is the broad field of creating smart systems, while ML is a subset where systems learn patterns from data.",
                "AI is the overarching umbrella; Machine Learning is a subset focused on data-driven learning, and Deep Learning is a neural-network subset of ML.");

        saveQ(assessment, "MCQ_MULTI", "Deep Learning", "ABSOLUTE_BEGINNER",
                "Select ALL statements that are true about Deep Learning (select two):",
                List.of(
                        "It uses multi-layered artificial neural networks.",
                        "It excels at unstructured data like images, audio, and text.",
                        "It strictly requires manual if-else rules for every feature.",
                        "It has nothing to do with Machine Learning."
                ),
                "It uses multi-layered artificial neural networks.,It excels at unstructured data like images, audio, and text.",
                "Deep Learning relies on layered neural networks that automatically learn hierarchical representations from unstructured data.");

        saveQ(assessment, "TRUE_FALSE", "Generative AI", "ABSOLUTE_BEGINNER",
                "True or False: Traditional predictive AI classifies or scores existing data, whereas Generative AI creates new text, code, or images.",
                List.of("True", "False"),
                "True",
                "Discriminative/predictive models predict labels or numbers; Generative AI synthesizes new content.");

        saveQ(assessment, "FILL_BLANK", "AI Terminology", "ABSOLUTE_BEGINNER",
                "The process of using a trained AI model to generate a prediction or answer on new input is called ____.",
                List.of(),
                "inference|model inference",
                "Training learns weights from datasets; inference runs the trained model on live user inputs.");

        saveQ(assessment, "SCENARIO", "Real-World AI", "ABSOLUTE_BEGINNER",
                "Scenario: A support team wants incoming customer emails automatically tagged as Billing, Bug, or Praise. Which AI capability fits best?",
                List.of(
                        "Text classification using Machine Learning",
                        "Text-to-video image synthesis",
                        "Manual spreadsheet sorting",
                        "Autonomous physical robotics"
                ),
                "Text classification using Machine Learning",
                "Categorizing incoming messages into predefined labels is a classic supervised text classification problem.");

        saveQ(assessment, "SHORT_ANSWER", "AI Basics", "ABSOLUTE_BEGINNER",
                "In 1-2 sentences, explain why training data quality matters for an AI system (using module " + module.getTitle() + ").",
                List.of(),
                "data quality, bias, accurate predictions, patterns, garbage in garbage out",
                "AI models learn directly from historical examples; noisy, incomplete, or biased data causes inaccurate or biased outputs.");
    }

    private void seedPhase2Questions(Assessment assessment, LearningModule module) throws Exception {
        saveQ(assessment, "MCQ_SINGLE", "Tokens & Context", "BEGINNER",
                "What is a token in a Large Language Model (LLM)?",
                List.of(
                        "A small chunk of text (word, subword, or punctuation) that the model reads and predicts sequentially.",
                        "A hardware GPU chip used to cool servers.",
                        "A fixed 100-page PDF file.",
                        "An encryption key stored inside the browser."
                ),
                "A small chunk of text (word, subword, or punctuation) that the model reads and predicts sequentially.",
                "LLMs split input text into subword tokens (~3-4 characters in English) before converting them into vectors.");

        saveQ(assessment, "MCQ_MULTI", "LLM Architecture", "BEGINNER",
                "Which two factors are governed by an LLM's context window?",
                List.of(
                        "Maximum conversation + retrieved document text considered in one request",
                        "Prompt + completion token budget per turn",
                        "Your Wi-Fi download speed",
                        "The monitor resolution on your laptop"
                ),
                "Maximum conversation + retrieved document text considered in one request,Prompt + completion token budget per turn",
                "The context window caps the combined tokens of system instructions, history, retrieved context, and generated output.");

        saveQ(assessment, "TRUE_FALSE", "Embeddings", "BEGINNER",
                "True or False: Embeddings represent text meanings as numeric vectors so semantically similar sentences lie close together.",
                List.of("True", "False"),
                "True",
                "Embeddings map meaning into vector space, enabling semantic similarity search beyond exact keyword matching.");

        saveQ(assessment, "FILL_BLANK", "Transformers", "BEGINNER",
                "The core mechanism in Transformer architectures that lets a model weigh relationships between distant words in a sentence is called self-____.",
                List.of(),
                "attention|self-attention",
                "Self-attention allows every token to attend to relevant context tokens regardless of distance.");

        saveQ(assessment, "SCENARIO", "Training vs Inference", "BEGINNER",
                "Scenario: You want an LLM to always reply in your company's legal tone using latest quarterly policies that update weekly. What is usually better than retraining from scratch?",
                List.of(
                        "Combining system prompt instructions with Retrieval-Augmented Generation (RAG) at inference time",
                        "Pre-training a brand-new 70B foundation model every Friday",
                        "Removing the context window entirely",
                        "Hardcoding static HTML pages"
                ),
                "Combining system prompt instructions with Retrieval-Augmented Generation (RAG) at inference time",
                "RAG injects fresh external facts at inference time without expensive model retraining.");

        saveQ(assessment, "PRACTICAL", "LLM Prompt Design", "BEGINNER",
                "Practical Exercise: Write a short 3-line system instruction telling an LLM to explain 'Embeddings' to a non-technical beginner using a library analogy.",
                List.of(),
                "beginner, simple, analogy, library, embeddings",
                "A strong system prompt sets the audience level, role, tone, and concrete analogy constraint.");
    }

    private void seedPhase3Questions(Assessment assessment, LearningModule module) throws Exception {
        saveQ(assessment, "MCQ_SINGLE", "Prompt Roles", "BEGINNER",
                "What is the primary purpose of the 'system' role in chat-completion APIs?",
                List.of(
                        "Define persistent behavior, rules, persona, and output format constraints.",
                        "Store user credit card numbers.",
                        "Compile Java bytecode.",
                        "Bypass authentication checks."
                ),
                "Define persistent behavior, rules, persona, and output format constraints.",
                "System instructions guide how the model responds across the conversation.");

        saveQ(assessment, "MCQ_MULTI", "Prompting Techniques", "BEGINNER",
                "Select TWO techniques that improve reliability of structured outputs (e.g., JSON):",
                List.of(
                        "Providing 2-3 few-shot input/output examples",
                        "Explicitly specifying field names, types, and schema rules",
                        "Asking the model to guess randomly",
                        "Omitting all formatting instructions"
                ),
                "Providing 2-3 few-shot input/output examples,Explicitly specifying field names, types, and schema rules",
                "Few-shot demonstrations paired with explicit schema constraints significantly reduce formatting drift.");

        saveQ(assessment, "TRUE_FALSE", "Zero-Shot vs Few-Shot", "BEGINNER",
                "True or False: Zero-shot prompting includes several solved examples inside the prompt before asking the real question.",
                List.of("True", "False"),
                "False",
                "Zero-shot gives only the instruction without examples; few-shot includes examples.");

        saveQ(assessment, "FILL_BLANK", "Structured Outputs", "BEGINNER",
                "When you include 2 or 3 input-output demonstrations inside a prompt to teach a pattern, it is called ____-shot prompting.",
                List.of(),
                "few|few-shot",
                "Few-shot prompting guides formatting and reasoning through examples.");

        saveQ(assessment, "PRACTICAL", "Prompt Engineering", "BEGINNER",
                "Practical Exercise: Draft a few-shot prompt snippet that extracts 'topic' and 'difficulty' as JSON from a lesson title.",
                List.of(),
                "json, topic, difficulty, example, output",
                "Good structured prompts declare the schema keys and show at least one input -> JSON example.");
    }

    private void seedPhase4Questions(Assessment assessment, LearningModule module) throws Exception {
        saveQ(assessment, "MCQ_SINGLE", "Local LLMs & Ollama", "BEGINNER",
                "Why do developers run local models with tools like Ollama?",
                List.of(
                        "Data privacy, offline development, and zero per-token API cost during experimentation.",
                        "Because local laptops always have infinite VRAM.",
                        "To avoid using HTTP or JSON anywhere.",
                        "Because cloud models cannot process English text."
                ),
                "Data privacy, offline development, and zero per-token API cost during experimentation.",
                "Local inference keeps sensitive data on-device and removes metered API costs during dev/test.");

        saveQ(assessment, "MCQ_MULTI", "Developer Workflow", "BEGINNER",
                "Which two practices help integrate AI APIs safely in a backend service?",
                List.of(
                        "Storing API keys in environment variables or secret managers on the backend",
                        "Applying timeouts, retries, and rate limits around outbound LLM calls",
                        "Hardcoding OPENAI_API_KEY inside Angular frontend TypeScript files",
                        "Disabling input validation for user prompts"
                ),
                "Storing API keys in environment variables or secret managers on the backend,Applying timeouts, retries, and rate limits around outbound LLM calls",
                "Never leak secret keys to browser bundles; protect server-to-LLM calls with timeouts and rate limits.");

        saveQ(assessment, "TRUE_FALSE", "Markdown & AI Tools", "BEGINNER",
                "True or False: Writing clear Markdown specifications makes AI coding assistants generate more accurate implementations.",
                List.of("True", "False"),
                "True",
                "Structured Markdown context clarifies architecture, constraints, and acceptance criteria.");

        saveQ(assessment, "FILL_BLANK", "API Security", "BEGINNER",
                "Sensitive LLM credentials like OPENAI_API_KEY must stay on the server and never be exposed in the ____.",
                List.of(),
                "frontend|client|browser",
                "Browser code is readable by anyone; API secrets belong strictly in backend configuration.");

        saveQ(assessment, "SCENARIO", "Tool Selection", "BEGINNER",
                "Scenario: A healthcare startup must prototype LLM summarization on internal clinic notes that cannot leave their private network. What should they choose?",
                List.of(
                        "Self-hosted open-weight model via Ollama / private VPC inference",
                        "Pasting patient records into public unauthenticated forms",
                        "Sending keys in URL query strings to a third-party blog",
                        "Turning off TLS everywhere"
                ),
                "Self-hosted open-weight model via Ollama / private VPC inference",
                "Local or private-VPC open-weight models preserve strict data residency.");
    }

    private void seedPhase5Questions(Assessment assessment, LearningModule module) throws Exception {
        saveQ(assessment, "MCQ_SINGLE", "RAG Pipeline", "INTERMEDIATE",
                "In a standard RAG architecture, what happens right after a user submits a question?",
                List.of(
                        "The query is embedded and matched against a vector database to retrieve relevant chunks before calling the LLM.",
                        "The entire internet is re-indexed into MySQL tables.",
                        "The vector database directly trains a new GPT checkpoint.",
                        "The frontend skips the backend and guesses an answer."
                ),
                "The query is embedded and matched against a vector database to retrieve relevant chunks before calling the LLM.",
                "Retrieve -> Augment prompt context -> Generate grounded answer.");

        saveQ(assessment, "MCQ_MULTI", "Vector Databases", "INTERMEDIATE",
                "Select TWO important concepts when chunking documents for RAG:",
                List.of(
                        "Chunk size balances context completeness with retrieval precision",
                        "Chunk overlap prevents splitting key ideas across boundaries",
                        "Removing all metadata prevents filtering",
                        "Shuffling characters randomly improves vector similarity"
                ),
                "Chunk size balances context completeness with retrieval precision,Chunk overlap prevents splitting key ideas across boundaries",
                "Proper chunk size + overlap + metadata filtering drive high retrieval recall and precision.");

        saveQ(assessment, "TRUE_FALSE", "Hallucination Mitigation", "INTERMEDIATE",
                "True or False: Instructing an LLM to answer strictly from retrieved context and say 'I don't know' when missing reduces hallucinations.",
                List.of("True", "False"),
                "True",
                "Grounding instructions and citation requirements curb ungrounded fabrication.");

        saveQ(assessment, "FILL_BLANK", "Similarity Search", "INTERMEDIATE",
                "A common distance metric used to compare two normalized embedding vectors is ____ similarity.",
                List.of(),
                "cosine",
                "Cosine similarity measures the angle between two embedding vectors regardless of magnitude.");

        saveQ(assessment, "PRACTICAL", "RAG Debugging", "INTERMEDIATE",
                "Practical Exercise: A RAG bot misses answers buried at the edge of paragraphs. List two pipeline improvements you would apply.",
                List.of(),
                "overlap, chunk, reranking, metadata, hybrid search",
                "Adding chunk overlap, tuning chunk size, hybrid BM25+vector retrieval, and cross-encoder reranking resolve boundary misses.");
    }

    private void seedPhase6Questions(Assessment assessment, LearningModule module) throws Exception {
        saveQ(assessment, "MCQ_SINGLE", "Agent Loop", "INTERMEDIATE",
                "What differentiates an AI Agent from a single-turn LLM call?",
                List.of(
                        "An agent iterates through planning, tool/function calling, observing outputs, and deciding next steps toward a goal.",
                        "An agent uses a bigger font size in CSS.",
                        "An agent cannot use memory or external APIs.",
                        "An agent always ignores system constraints."
                ),
                "An agent iterates through planning, tool/function calling, observing outputs, and deciding next steps toward a goal.",
                "Agents close the loop: Reason -> Act (tools) -> Observe -> Iterate.");

        saveQ(assessment, "MCQ_MULTI", "Tools & Safety", "INTERMEDIATE",
                "Select TWO safeguards needed when an agent executes external tools:",
                List.of(
                        "Schema validation and strict permission scoping on tool arguments",
                        "Maximum step/iteration limits to avoid infinite agent loops",
                        "Allowing arbitrary shell deletion without confirmation",
                        "Disabling logging so errors stay hidden"
                ),
                "Schema validation and strict permission scoping on tool arguments,Maximum step/iteration limits to avoid infinite agent loops",
                "Bound loops and validate/authorize every tool invocation.");

        saveQ(assessment, "TRUE_FALSE", "Agent Memory", "INTERMEDIATE",
                "True or False: Short-term memory holds current task steps, whereas long-term memory persists user preferences or facts across sessions.",
                List.of("True", "False"),
                "True",
                "Separating working scratchpad memory from persistent vector/DB memory enables stateful continuity.");

        saveQ(assessment, "SCENARIO", "Multi-Agent Workflows", "INTERMEDIATE",
                "Scenario: You need a system that researches company filings, verifies numbers against spreadsheets, and drafts an executive brief. Which architecture helps most?",
                List.of(
                        "Multi-agent workflow with specialized Researcher, Verifier, and Writer roles coordinated by an orchestrator",
                        "One unguided prompt asking for everything with zero verification tools",
                        "Static hardcoded lorem-ipsum templates",
                        "Removing tool access from the LLM"
                ),
                "Multi-agent workflow with specialized Researcher, Verifier, and Writer roles coordinated by an orchestrator",
                "Separating specialized responsibilities with verification tools improves reliability on complex workflows.");

        saveQ(assessment, "SHORT_ANSWER", "Agent Evaluation", "INTERMEDIATE",
                "Explain how you would prevent prompt injection when an AI agent reads untrusted web pages or documents.",
                List.of(),
                "delimiters, untrusted, system instructions, validation, least privilege, human confirmation",
                "Isolate retrieved content in explicit delimiters, never grant unrestricted tools, validate arguments, and require confirmation for side effects.");
    }

    private void saveQ(
            Assessment assessment,
            String type,
            String topic,
            String difficulty,
            String questionText,
            List<String> options,
            String correctAnswer,
            String explanation) throws Exception {
        questionRepository.save(AssessmentQuestion.builder()
                .assessment(assessment)
                .questionType(type)
                .topic(topic)
                .difficultyLevel(difficulty)
                .question(questionText)
                .optionsJson(objectMapper.writeValueAsString(options))
                .correctAnswer(correctAnswer)
                .rubric(explanation)
                .explanation(explanation)
                .marks(1)
                .aiGenerated(false)
                .reviewStatus("APPROVED")
                .active(true)
                .build());
    }
}
