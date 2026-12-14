package com.example.rankisa.catalog;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class CertificationCatalog {
    private final List<Certification> certifications;

    public CertificationCatalog(
            @Value("${rankisa.exam.caa.fee-rupees:1999}") int associateFeeRupees,
            @Value("${rankisa.exam.cap.fee-rupees:${rankisa.exam.fee-rupees:1999}}") int professionalFeeRupees,
            @Value("${rankisa.exam.caia.fee-rupees:1999}") int architectFeeRupees,
            @Value("${rankisa.exam.cgas.fee-rupees:1999}") int generativeAiSpecialistFeeRupees,
            @Value("${rankisa.exam.caais.fee-rupees:1999}") int agenticAiSpecialistFeeRupees,
            @Value("${rankisa.exam.caap.fee-rupees:${rankisa.exam.fee-rupees:1999}}") int accountingProfessionalFeeRupees,
            @Value("${rankisa.exam.cahrp.fee-rupees:${rankisa.exam.fee-rupees:1999}}") int hrProfessionalFeeRupees,
            @Value("${rankisa.exam.caifp.fee-rupees:${rankisa.exam.fee-rupees:1999}}") int financeProfessionalFeeRupees,
            @Value("${rankisa.exam.caimp.fee-rupees:${rankisa.exam.fee-rupees:1999}}") int marketingProfessionalFeeRupees,
            @Value("${rankisa.exam.caibp.fee-rupees:${rankisa.exam.fee-rupees:1999}}") int bankingProfessionalFeeRupees,
            @Value("${rankisa.exam.caba.fee-rupees:${rankisa.exam.fee-rupees:1999}}") int businessAnalystFeeRupees,
            @Value("${rankisa.exam.cad.fee-rupees:${rankisa.exam.fee-rupees:1999}}") int softwareDeveloperFeeRupees,
            @Value("${rankisa.exam.catap.fee-rupees:${rankisa.exam.fee-rupees:1999}}") int talentAcquisitionFeeRupees,
            @Value("${rankisa.exam.cahpp.fee-rupees:${rankisa.exam.fee-rupees:1999}}") int healthcarePharmaFeeRupees) {
        if (associateFeeRupees < 0 || professionalFeeRupees < 0 || architectFeeRupees < 0
                || generativeAiSpecialistFeeRupees < 0 || agenticAiSpecialistFeeRupees < 0
                || accountingProfessionalFeeRupees < 0 || hrProfessionalFeeRupees < 0
                || financeProfessionalFeeRupees < 0 || marketingProfessionalFeeRupees < 0
                || bankingProfessionalFeeRupees < 0 || businessAnalystFeeRupees < 0
                || softwareDeveloperFeeRupees < 0 || talentAcquisitionFeeRupees < 0
                || healthcarePharmaFeeRupees < 0) {
            throw new IllegalArgumentException("Certification fees cannot be negative.");
        }
        this.certifications = List.of(
                exam("CAA", "Certified AI Associate (CAA) – Basic Level", "BASIC LEVEL",
                        "Foundational AI ideas, everyday machine learning, data, prompts, and responsible use.",
                        detail(List.of("Students", "Career switchers", "Business users", "Analysts", "New to AI"),
                                "Comfort using a computer and everyday software. No coding or machine learning background needed.",
                                List.of(
                                        topic("What AI is, and where people use it day to day", "Everyday examples, limits of AI, and where a person should stay in charge"),
                                        topic("Machine learning basics: training, prediction, and checking results", "How models learn from examples, make predictions, and how results are checked"),
                                        topic("Data quality, features, and common problems in datasets", "Missing data, bias in the data, and why poor inputs lead to poor answers"),
                                        topic("Writing prompts that produce useful, reliable answers", "Clear instructions, context, and checking an answer before you rely on it"),
                                        topic("Responsible use, including bias, privacy, and when not to rely on AI", "Privacy, fairness, and situations where AI should not make the decision")),
                                List.of(blueprint("What AI is, day to day", 20), blueprint("Machine learning basics", 25),
                                        blueprint("Data quality and datasets", 20), blueprint("Writing useful prompts", 20),
                                        blueprint("Responsible use", 15)),
                                List.of("Explain what AI can and cannot do in everyday work",
                                        "Spot weak data and unreliable model results",
                                        "Write a clearer prompt and check the answer",
                                        "Use AI with privacy and fairness in mind"),
                                "Questions use plain language and everyday examples. No programming is required."),
                        associateFeeRupees),
                exam("CAP", "Certified AI Professional (CAP) – Advanced Level", "ADVANCED LEVEL",
                        "Machine learning, deep learning, LLMs, RAG, AI agents, and responsible AI.",
                        detail(List.of("Practitioners", "Data analysts", "Software engineers", "Technical leads", "Moving beyond basics"),
                                "Familiarity with basic AI ideas, such as the CAA topics. Coding experience is helpful but not required to sit the exam.",
                                List.of(
                                        topic("Supervised and unsupervised machine learning, and how to evaluate models", "Training, prediction, accuracy, and choosing a method for the problem"),
                                        topic("Deep learning and neural network fundamentals", "How neural networks learn and where deep learning is a fit"),
                                        topic("How large language models are built and applied", "Tokens, training, and practical uses of language models"),
                                        topic("Retrieval-augmented generation (RAG) and grounding answers in source data", "Retrieving source text so answers stay tied to known documents"),
                                        topic("AI agents that plan work and use tools", "Planning steps and calling tools to finish a task"),
                                        topic("Responsible AI controls for advanced systems", "Evaluation, oversight, and limits for higher-risk systems")),
                                List.of(blueprint("Supervised and unsupervised machine learning", 20),
                                        blueprint("Deep learning fundamentals", 15),
                                        blueprint("Large language models", 20),
                                        blueprint("Retrieval-augmented generation", 15),
                                        blueprint("AI agents and tools", 15),
                                        blueprint("Responsible AI controls", 15)),
                                List.of("Choose and evaluate a machine learning approach",
                                        "Explain how language models and RAG are applied",
                                        "Describe an agent that plans work and uses tools",
                                        "Apply responsible-AI controls to an advanced system"),
                                "Questions are scenario-based. They test judgment, not a single vendor's product."),
                        professionalFeeRupees),
                exam("CAIA", "Certified AI Architect (CAIA) – Professional Level", "PROFESSIONAL LEVEL",
                        "Professional certification for AI system design and architecture: enterprise architecture, LLM orchestration, agentic systems, RAG and GraphRAG, infrastructure, security, and production strategy.",
                        detail(List.of("Solution architects", "Platform engineers", "Technical leads", "Enterprise architects", "Designing AI systems"),
                                "Experience designing software systems. Familiarity with APIs, data stores, and how production services are run.",
                                List.of(
                                        topic("Enterprise architecture for AI platforms", "How AI services fit with existing systems, data, and teams"),
                                        topic("Orchestrating large language models and multi-step workflows", "Routing work across models and steps with clear handoffs"),
                                        topic("Designing agentic systems and how work is handed off", "Boundaries, approvals, and ownership between agents and people"),
                                        topic("RAG and GraphRAG for knowledge-heavy applications", "Retrieval design, including graph-based knowledge, for grounded answers"),
                                        topic("Infrastructure, scaling, and running systems in production", "Capacity, reliability, and how an AI platform is operated"),
                                        topic("Security, governance, and a production strategy", "Access, data protection, and a plan for going live")),
                                List.of(blueprint("Enterprise architecture for AI platforms", 18),
                                        blueprint("LLM orchestration and workflows", 18),
                                        blueprint("Agentic system design", 16),
                                        blueprint("RAG and GraphRAG", 16),
                                        blueprint("Infrastructure and production", 16),
                                        blueprint("Security, governance, and strategy", 16)),
                                List.of("Design an AI platform that fits an existing enterprise",
                                        "Choose an orchestration and retrieval approach",
                                        "Set boundaries for agent handoffs and approvals",
                                        "Plan security, scale, and production operations"),
                                "Questions are scenario-based and technology-neutral. They test architecture decisions, not one cloud vendor."),
                        architectFeeRupees),
                exam("CGAS", "Certified Generative AI Specialist (CGAS)", "SPECIALIST LEVEL",
                        "Generative AI, large language models, prompt engineering, embeddings, RAG, fine-tuning, AI agents, and multimodal AI. Build and evaluate practical generative AI solutions.",
                        detail(List.of("Developers", "Product builders", "AI practitioners", "Technical specialists", "Building generative AI"),
                                "Comfort with software concepts and APIs. A basic understanding of language models is helpful.",
                                List.of(
                                        topic("Generative AI fundamentals and large language model concepts", "How generative models produce text and where they fail"),
                                        topic("Prompt engineering and reliable model outputs", "Instructions, examples, and checks that make outputs more reliable"),
                                        topic("Embeddings, vector search, and retrieval-augmented generation", "Turning text into vectors and retrieving the passages that matter"),
                                        topic("Fine-tuning and selecting models for a task", "When to prompt, retrieve, or adapt a model"),
                                        topic("AI agents, tool calling, and multimodal AI", "Tools, images, and other inputs in a generative workflow"),
                                        topic("Evaluation and responsible AI", "Measuring quality and using generative AI responsibly")),
                                List.of(blueprint("Generative AI and language models", 18),
                                        blueprint("Prompt engineering", 16),
                                        blueprint("Embeddings and RAG", 18),
                                        blueprint("Fine-tuning and model selection", 16),
                                        blueprint("Agents, tools, and multimodal AI", 16),
                                        blueprint("Evaluation and responsible AI", 16)),
                                List.of("Design a generative AI feature for a real task",
                                        "Choose prompting, retrieval, or fine-tuning",
                                        "Add tools or multimodal inputs where they help",
                                        "Evaluate quality and responsible use"),
                                "Questions are scenario-based. Framework and provider names are examples, not the subject of the exam."),
                        generativeAiSpecialistFeeRupees),
                exam("CAAIS", "Certified Agentic AI Specialist (CAAIS)", "SPECIALIST LEVEL",
                        "Design, evaluate, secure, and operate agentic AI systems that plan tasks, use tools, and coordinate workflows.",
                        detail(List.of("AI engineers", "Automation builders", "Platform developers", "Technical leads", "Building agents"),
                                "Experience with APIs and language-model applications. Familiarity with tool calling is helpful.",
                                List.of(
                                        topic("Foundations of agentic AI and autonomous systems", "What an agent is, and how much autonomy is appropriate"),
                                        topic("LLM reasoning, planning, and task decomposition", "Breaking a goal into steps the model can carry out"),
                                        topic("AI agents, tools, function calling, and external integrations", "Letting an agent call approved tools and external systems"),
                                        topic("Agent memory, context management, and RAG", "What the agent remembers, and how it retrieves source material"),
                                        topic("Multi-agent systems and orchestration", "How several agents divide work and hand it off"),
                                        topic("Evaluation, security guardrails, and governance", "Tests, limits, and approval for risky actions"),
                                        topic("Production deployment, monitoring, and reliability", "Running agents in production and noticing when they fail")),
                                List.of(blueprint("Foundations of agentic AI", 15),
                                        blueprint("Reasoning, planning, and decomposition", 15),
                                        blueprint("Tools and external integrations", 14),
                                        blueprint("Memory, context, and RAG", 14),
                                        blueprint("Multi-agent orchestration", 14),
                                        blueprint("Evaluation, guardrails, and governance", 14),
                                        blueprint("Deployment, monitoring, and reliability", 14)),
                                List.of("Design an agent that plans and calls tools",
                                        "Add memory and retrieval without losing control",
                                        "Split work across agents with clear handoffs",
                                        "Evaluate, guard, and operate an agent in production"),
                                "Questions are scenario-based. They focus on control, evaluation, and safe tool use."),
                        agenticAiSpecialistFeeRupees),
                exam("CAAP", "Certified AI Accounting Professional (CAAP)", "PROFESSIONAL LEVEL",
                        "Apply AI to accounting workflows, financial statements, bookkeeping, invoicing, tax compliance, auditing, and fraud detection.",
                        detail(List.of("Accountants", "Bookkeepers", "Auditors", "Finance operations", "Accounting teams"),
                                "Working knowledge of accounting workflows such as bookkeeping, invoices, and financial statements. No programming background needed.",
                                List.of(
                                        topic("AI fundamentals for accounting", "Where AI fits in day-to-day accounting work, and where it does not"),
                                        topic("Generative AI for bookkeeping and financial statements", "Drafting, checking, and explaining entries and statements"),
                                        topic("Automated invoice and expense processing", "Extracting details, matching documents, and reviewing exceptions"),
                                        topic("AI for taxation and compliance", "Using AI to prepare and check compliance work with a person in review"),
                                        topic("Fraud detection and AI-powered auditing", "Spotting unusual patterns and supporting an audit"),
                                        topic("AI agents and RAG for accounting workflows", "Agents and source documents for accounting questions"),
                                        topic("Responsible AI in accounting", "Accuracy, confidentiality, and professional judgment")),
                                List.of(blueprint("AI fundamentals for accounting", 15),
                                        blueprint("Bookkeeping and financial statements", 15),
                                        blueprint("Invoice and expense processing", 14),
                                        blueprint("Taxation and compliance", 14),
                                        blueprint("Fraud detection and auditing", 14),
                                        blueprint("Agents and RAG for accounting", 14),
                                        blueprint("Responsible AI in accounting", 14)),
                                List.of("Apply AI to bookkeeping and statement review",
                                        "Automate invoice and expense checks with human review",
                                        "Use source documents for accounting answers",
                                        "Keep confidentiality and professional judgment in place"),
                                "Questions use accounting scenarios. They do not replace professional accounting advice."),
                        accountingProfessionalFeeRupees),
                exam("CAHRP", "Certified AI-Powered HR Professional (CAHRP)", "PROFESSIONAL LEVEL",
                        "Apply AI responsibly across recruitment, employee support, people analytics, learning, workforce planning, and HR operations.",
                        detail(List.of("HR professionals", "Recruiters", "People partners", "HR operations", "Talent teams"),
                                "Working knowledge of HR processes such as hiring, onboarding, and employee support. No programming background needed.",
                                List.of(
                                        topic("AI foundations and generative AI prompting for HR", "Everyday AI use and prompts written for HR work"),
                                        topic("AI in recruitment, selection, onboarding, and performance management", "Where AI can assist, and where a person must decide"),
                                        topic("Learning, talent, workforce planning, employee support, and total rewards", "Applying AI across the employee lifecycle"),
                                        topic("People analytics and predictive models", "Reading people data without over-claiming what a model knows"),
                                        topic("Bias, fairness, privacy, and responsible AI in HR", "Fairness and employee privacy in people decisions"),
                                        topic("Legal compliance, governance, and AI adoption in HR", "Governance and a practical way to adopt AI in an HR team")),
                                List.of(blueprint("Foundations and prompting for HR", 18),
                                        blueprint("Recruitment, onboarding, and performance", 18),
                                        blueprint("Learning, talent, and workforce planning", 16),
                                        blueprint("People analytics", 16),
                                        blueprint("Bias, fairness, and privacy", 16),
                                        blueprint("Compliance, governance, and adoption", 16)),
                                List.of("Use AI in hiring and employee support with a person in review",
                                        "Read people analytics without treating a score as a decision",
                                        "Write HR prompts that protect employee privacy",
                                        "Plan responsible AI adoption for an HR team"),
                                "Questions use HR scenarios. Employment decisions stay with people, not the model."),
                        hrProfessionalFeeRupees),
                exam("CAIFP", "Certified AI Finance Professional (CAIFP)", "PROFESSIONAL LEVEL",
                        "Apply AI across financial planning, accounting, banking, investment, risk, fraud prevention, audit, and regulatory compliance.",
                        detail(List.of("Finance professionals", "FP&A analysts", "Risk and audit teams", "Banking staff", "Finance operations"),
                                "Working knowledge of finance work such as planning, accounting, or risk. No programming background needed.",
                                List.of(
                                        topic("AI foundations and generative AI prompting for finance", "Practical AI use and prompts for finance tasks"),
                                        topic("AI in accounting, financial close, and financial planning and analysis", "Close, forecasts, and analysis with a person checking the result"),
                                        topic("AI in banking, lending, investing, trading, and risk management", "Where AI supports a finance decision and where it must not decide alone"),
                                        topic("Fraud detection, anti-money laundering, audit, and financial controls", "Using AI to flag issues for investigation"),
                                        topic("Model risk, governance, privacy, and financial regulation", "Controls, privacy, and regulatory expectations"),
                                        topic("AI adoption, agents, and the evolving finance role", "How finance teams adopt agents without giving up control")),
                                List.of(blueprint("Foundations and prompting for finance", 18),
                                        blueprint("Accounting, close, and FP&A", 18),
                                        blueprint("Banking, investing, and risk", 16),
                                        blueprint("Fraud, AML, audit, and controls", 16),
                                        blueprint("Model risk, privacy, and regulation", 16),
                                        blueprint("Adoption, agents, and the finance role", 16)),
                                List.of("Apply AI to close, planning, and analysis with review",
                                        "Use AI to flag fraud and control issues",
                                        "Explain model risk and privacy limits in finance",
                                        "Plan how a finance team adopts AI"),
                                "Questions use finance scenarios. They do not replace regulated financial advice."),
                        financeProfessionalFeeRupees),
                exam("CAIMP", "Certified AI Marketing Professional (CAIMP)", "PROFESSIONAL LEVEL",
                        "Apply AI across marketing strategy, content, search, advertising, customer engagement, measurement, and responsible data use.",
                        detail(List.of("Marketers", "Content teams", "Growth teams", "Brand managers", "Marketing operations"),
                                "Working knowledge of marketing work such as content, campaigns, or measurement. No programming background needed.",
                                List.of(
                                        topic("AI foundations and generative AI prompting for marketing", "Prompts and review habits for marketing work"),
                                        topic("AI for content, creative, brand, search, and answer engines", "Creating and checking content, including search and answer-engine visibility"),
                                        topic("AI in advertising, personalization, customer data, and segmentation", "Targeting and segments without misusing customer data"),
                                        topic("AI for email, social media, and customer engagement", "Drafting and routing engagement with a person in review"),
                                        topic("Experimentation, measurement, and marketing performance", "Testing what worked and reading the result"),
                                        topic("Ethics, privacy, regulation, brand safety, and AI adoption", "Brand safety, privacy, and a practical adoption plan")),
                                List.of(blueprint("Foundations and prompting for marketing", 18),
                                        blueprint("Content, brand, and search", 18),
                                        blueprint("Advertising, personalization, and segmentation", 16),
                                        blueprint("Email, social, and engagement", 16),
                                        blueprint("Experimentation and measurement", 16),
                                        blueprint("Ethics, privacy, and brand safety", 16)),
                                List.of("Use AI for content and campaigns with brand review",
                                        "Segment and personalize without misusing customer data",
                                        "Measure whether an AI-assisted campaign worked",
                                        "Adopt AI with privacy and brand safety in place"),
                                "Questions use marketing scenarios. They test judgment about content, data, and measurement."),
                        marketingProfessionalFeeRupees),
                exam("CAIBP", "Certified AI Banking Professional (CAIBP)", "PROFESSIONAL LEVEL",
                        "Apply AI across banking customer service, credit, fraud prevention, risk, compliance, and operations.",
                        detail(List.of("Bankers", "Credit officers", "Fraud and risk teams", "Compliance teams", "Banking operations"),
                                "Working knowledge of banking work such as customer service, credit, payments, or compliance. No programming background needed.",
                                List.of(
                                        topic("AI foundations for banking", "Where AI fits in a bank, and where a person stays accountable"),
                                        topic("Generative AI and prompting for banking", "Prompts and review for customer and internal banking work"),
                                        topic("AI in customer service and digital banking", "Assisting customers without handing over the decision"),
                                        topic("AI in credit, lending, and underwriting", "Supporting credit work with documented human review"),
                                        topic("AI in fraud, payments, and financial crime", "Flagging suspicious activity for investigation"),
                                        topic("AI in risk management and treasury", "Using models as input to risk and treasury judgment"),
                                        topic("AI in compliance, KYC, and regulatory reporting", "Helping with checks and reports that people still own"),
                                        topic("AI in operations and process automation", "Automating repeatable operations with exceptions reviewed"),
                                        topic("Data, privacy, security, and model governance", "Customer data, security, and control of models"),
                                        topic("AI adoption, agents, and the future banking role", "Adopting agents while keeping banking accountability")),
                                List.of(blueprint("AI foundations for banking", 10),
                                        blueprint("Generative AI and prompting for banking", 10),
                                        blueprint("Customer service and digital banking", 10),
                                        blueprint("Credit, lending, and underwriting", 10),
                                        blueprint("Fraud, payments, and financial crime", 10),
                                        blueprint("Risk management and treasury", 10),
                                        blueprint("Compliance, KYC, and regulatory reporting", 10),
                                        blueprint("Operations and process automation", 10),
                                        blueprint("Data, privacy, security, and model governance", 10),
                                        blueprint("Adoption, agents, and the banking role", 10)),
                                List.of("Apply AI in service, credit, and operations with review",
                                        "Use AI to flag fraud and compliance issues",
                                        "Protect customer data and govern models",
                                        "Plan agent adoption without giving up accountability"),
                                "Questions use banking scenarios. They do not replace regulatory or credit policy."),
                        bankingProfessionalFeeRupees),
                exam("CABA", "Certified AI Business Analyst (CABA)", "PROFESSIONAL LEVEL",
                        "Use AI for requirements, process models, user stories, analysis, prototypes, and testing, with the analyst still accountable.",
                        detail(List.of("Business analysts", "Product analysts", "Process analysts", "Requirements leads", "Moving into AI"),
                                "Working knowledge of business analysis, such as requirements, stakeholders, or process models. No programming background needed.",
                                List.of(
                                        topic("Introduction to AI for business analysts", "What generative AI and language models can draft, and what the analyst must still judge"),
                                        topic("Prompt engineering", "Roles, context, constraints, output format, and reusable prompt templates"),
                                        topic("AI for requirements gathering", "Interviews, workshops, and checking AI notes against what stakeholders actually said"),
                                        topic("AI for BRD documentation", "Business need, scope, functional requirements, and quality constraints"),
                                        topic("AI for user stories", "Story format, acceptance criteria, INVEST, and splitting epics"),
                                        topic("AI for process modelling", "AS-IS and TO-BE processes, and BPMN decisions"),
                                        topic("AI for gap and impact analysis", "Current state versus the desired future, and who the change affects"),
                                        topic("AI for data analysis", "Questions, SQL, and checking the numbers before they go into a requirement"),
                                        topic("AI for wireframes and prototyping", "Low-detail layouts and interactive models used to test a design"),
                                        topic("AI for testing and QA", "Test cases and user acceptance testing tied back to requirements"),
                                        topic("AI agents for business analysts", "Connecting tools to sources, including MCP, without handing over the decision"),
                                        topic("Real-world business analysis project", "Starting from the problem, stakeholders, and objectives")),
                                List.of(blueprint("Introduction to AI for business analysts", 8),
                                        blueprint("Prompt engineering", 8),
                                        blueprint("AI for requirements gathering", 8),
                                        blueprint("AI for BRD documentation", 8),
                                        blueprint("AI for user stories", 8),
                                        blueprint("AI for process modelling", 9),
                                        blueprint("AI for gap and impact analysis", 8),
                                        blueprint("AI for data analysis", 9),
                                        blueprint("AI for wireframes and prototyping", 8),
                                        blueprint("AI for testing and QA", 8),
                                        blueprint("AI agents for business analysts", 9),
                                        blueprint("Real-world business analysis project", 9)),
                                List.of("Draft requirements and stories with AI, then confirm them with stakeholders",
                                        "Model an AS-IS and TO-BE process and explain the gap",
                                        "Turn analysis into wireframes, prototypes, and test cases",
                                        "Keep business judgment, sources, and acceptance with the analyst"),
                                "Questions use business-analysis scenarios. They do not replace stakeholder agreement or a signed-off requirement."),
                        businessAnalystFeeRupees),
                exam("CAD", "Certified AI Software Developer (CAD)", "PROFESSIONAL LEVEL",
                        "Build AI applications with language-model APIs, prompts, retrieval, agents, testing, and secure deployment.",
                        detail(List.of("Java developers", "Python developers", "Full-stack engineers", "Backend developers", "Moving into AI"),
                                "Working knowledge of Java or Python, REST APIs, and JSON. No machine learning background needed.",
                                List.of(
                                        topic("AI and software development fundamentals", "Tokens, context windows, inference, cloud versus local models"),
                                        topic("Large language models and API integration", "Chat APIs, streaming, function calling, retries, rate limits"),
                                        topic("Prompt engineering and structured outputs", "System instructions, few-shot, templates, validation, versioning"),
                                        topic("Embeddings, vector databases, and retrieval-augmented generation", "Chunking, hybrid search, reranking, RAG evaluation"),
                                        topic("AI application frameworks, agents, and tool integration", "Spring AI, LangChain, LangGraph, memory, MCP, human approval"),
                                        topic("Testing, evaluation, security, deployment, and monitoring", "Mocking LLMs, prompt injection, Docker, caching, cost control")),
                                List.of(blueprint("AI and software development fundamentals", 10),
                                        blueprint("Large language models and API integration", 12),
                                        blueprint("Prompt engineering and structured outputs", 10),
                                        blueprint("Embeddings and vector databases", 10),
                                        blueprint("Retrieval-augmented generation (RAG)", 12),
                                        blueprint("AI application frameworks", 10),
                                        blueprint("AI agents and tool integration", 10),
                                        blueprint("Testing, evaluation, and quality", 10),
                                        blueprint("Security and responsible development", 8),
                                        blueprint("Deployment, monitoring, and scalability", 8)),
                                List.of("Build a document assistant with embeddings, a vector database, and RAG",
                                        "Create chatbots with conversation memory and external API calls",
                                        "Build agents that call tools in multi-step workflows",
                                        "Deploy a secure, monitored AI backend with Docker"),
                                "Technology-neutral: Java, Python, and popular frameworks are used as examples. Questions are scenario-based."),
                        softwareDeveloperFeeRupees),
                exam("CATAP", "Certified AI Talent Acquisition Professional (CATAP)", "PROFESSIONAL LEVEL",
                        "Use AI for sourcing, screening, interviews, and candidate communication, while people make the hiring decision.",
                        detail(List.of("Recruiters", "Talent acquisition", "Sourcing specialists", "Hiring managers", "HR partners"),
                                "Working knowledge of recruiting, such as job ads, screening, or interviews. No programming background needed.",
                                List.of(
                                        topic("AI foundations for talent acquisition", "Where AI helps recruiting, and where a person still decides"),
                                        topic("Generative AI and prompting for recruiters", "Drafting ads and summaries, and keeping candidate data out of public tools"),
                                        topic("AI in job design, sourcing and employer branding", "Requirements, outreach, and wording that does not shut people out"),
                                        topic("AI in screening, matching and assessment", "Parsing CVs and matching skills against the role, not only titles or schools"),
                                        topic("AI in interviewing and candidate evaluation", "The same job-related questions for each candidate, and consent before recording"),
                                        topic("AI in candidate experience and engagement", "Chatbots and messages that say when the candidate is talking to AI"),
                                        topic("Fairness, bias and legal compliance", "Adverse impact, explainable results, and hiring rules people still own"),
                                        topic("Recruitment analytics and metrics", "Time to fill, offer acceptance, and whether a number is worth acting on"),
                                        topic("Data privacy, security and governance", "Collecting only the candidate data the hire needs, and deleting it on time"),
                                        topic("AI adoption, ATS integration and the future recruiter role", "A small pilot with an owner, tied to the applicant tracking system")),
                                List.of(blueprint("AI foundations for talent acquisition", 10),
                                        blueprint("Generative AI and prompting for recruiters", 10),
                                        blueprint("AI in job design, sourcing and employer branding", 10),
                                        blueprint("AI in screening, matching and assessment", 10),
                                        blueprint("AI in interviewing and candidate evaluation", 10),
                                        blueprint("AI in candidate experience and engagement", 10),
                                        blueprint("Fairness, bias and legal compliance", 10),
                                        blueprint("Recruitment analytics and metrics", 10),
                                        blueprint("Data privacy, security and governance", 10),
                                        blueprint("AI adoption, ATS integration and the future recruiter role", 10)),
                                List.of("Draft job ads and outreach with AI, then check them for fairness",
                                        "Screen and summarise candidates against criteria the hiring manager agreed",
                                        "Keep interviews structured, recorded only with consent, and decided by people",
                                        "Protect candidate data and read hiring metrics before changing the process"),
                                "Questions use recruiting scenarios. They do not replace a hiring decision or employment-law advice."),
                        talentAcquisitionFeeRupees),
                exam("CAHPP", "Certified AI Healthcare & Pharma Professional (CAHPP)", "PROFESSIONAL LEVEL",
                        "Use AI in care, drug development, safety, and operations, while qualified people remain accountable.",
                        detail(List.of("Clinicians", "Pharma teams", "Clinical research", "Drug safety", "Quality and operations"),
                                "Working knowledge of healthcare or pharma work, such as care, trials, safety, or manufacturing. No programming background needed.",
                                List.of(
                                        topic("AI foundations for healthcare and pharma", "Where AI supports analysis and drafting, and where a qualified person decides"),
                                        topic("Generative AI and prompting for health and pharma teams", "Drafts from supplied text, checked against sources, without public patient data"),
                                        topic("AI in clinical care and diagnostic support", "Alerts and image reads that a clinician reviews before they affect a patient"),
                                        topic("AI in drug discovery and development", "Ranking targets and molecules for scientists to test, not skipping the lab"),
                                        topic("AI in clinical trials", "Matching patients to eligibility for a clinician to confirm"),
                                        topic("AI in pharmacovigilance and drug safety", "Extracting adverse-event details for trained staff to review"),
                                        topic("AI in manufacturing, quality and supply chain", "Predicting faults and staying inside good manufacturing practice"),
                                        topic("AI in healthcare operations and patient engagement", "Draft visit notes and reminders, with consent and a person in the loop"),
                                        topic("Regulation, ethics, privacy and validation", "Health-data rules, software as a medical device, and proof a tool works here"),
                                        topic("AI adoption, governance and the future workforce", "A measured pilot with an owner, and a person who can override the tool")),
                                List.of(blueprint("AI foundations for healthcare and pharma", 10),
                                        blueprint("Generative AI and prompting for health and pharma teams", 10),
                                        blueprint("AI in clinical care and diagnostic support", 10),
                                        blueprint("AI in drug discovery and development", 10),
                                        blueprint("AI in clinical trials", 10),
                                        blueprint("AI in pharmacovigilance and drug safety", 10),
                                        blueprint("AI in manufacturing, quality and supply chain", 10),
                                        blueprint("AI in healthcare operations and patient engagement", 10),
                                        blueprint("Regulation, ethics, privacy and validation", 10),
                                        blueprint("AI adoption, governance and the future workforce", 10)),
                                List.of("Use AI drafts and alerts only after a qualified person has checked them",
                                        "Support discovery, trials, and safety work without skipping review",
                                        "Keep patient and product data inside approved tools and retention rules",
                                        "Pilot one defined problem with a baseline, an owner, and a way to override the tool"),
                                "Questions use healthcare and pharma scenarios. They do not replace clinical judgement, a licence, or regulatory advice."),
                        healthcarePharmaFeeRupees));
    }

    private static Certification exam(String code, String title, String levelLabel, String summary, Detail detail,
                                      int feeRupees) {
        return new Certification(code, title, levelLabel, summary, detail, 60, 90, 70, feeRupees);
    }

    private static Detail detail(List<String> audience, String prerequisites, List<Topic> topics,
                                 List<BlueprintItem> blueprint, List<String> outcomes, String note) {
        int scale = blueprint.stream().mapToInt(BlueprintItem::percent).max().orElse(1);
        return new Detail(audience, prerequisites, topics, blueprint, outcomes, note, scale);
    }

    private static Topic topic(String title, String detail) {
        return new Topic(title, detail);
    }

    private static BlueprintItem blueprint(String name, int percent) {
        return new BlueprintItem(name, percent);
    }

    public List<Certification> all() {
        return certifications;
    }

    public Certification require(String code) {
        String normalized = code == null ? "" : code.trim().toUpperCase();
        return certifications.stream()
                .filter(certification -> certification.code().equals(normalized))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Unknown certification."));
    }

    public record Certification(String code, String title, String levelLabel, String summary, Detail detail,
                                int questionCount, int durationMinutes, int passPercent, int feeRupees) {
        public int passingScore(int questionCount) {
            return (int) Math.ceil(questionCount * (passPercent / 100.0));
        }

        public long durationMillis() {
            return durationMinutes * 60_000L;
        }
    }

    public record Detail(List<String> audience, String prerequisites, List<Topic> topics,
                         List<BlueprintItem> blueprint, List<String> outcomes, String note, int blueprintScale) {
        public Detail {
            int total = blueprint.stream().mapToInt(BlueprintItem::percent).sum();
            if (total != 100) {
                throw new IllegalArgumentException("Exam blueprint must total 100 percent, was " + total
                        + " starting at " + blueprint.getFirst().name() + ".");
            }
        }
    }

    public record Topic(String title, String detail) {
    }

    public record BlueprintItem(String name, int percent) {
    }
}
