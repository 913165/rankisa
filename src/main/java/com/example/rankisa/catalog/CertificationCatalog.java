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
            @Value("${rankisa.exam.caibp.fee-rupees:${rankisa.exam.fee-rupees:1999}}") int bankingProfessionalFeeRupees) {
        if (associateFeeRupees < 0 || professionalFeeRupees < 0 || architectFeeRupees < 0
                || generativeAiSpecialistFeeRupees < 0 || agenticAiSpecialistFeeRupees < 0
                || accountingProfessionalFeeRupees < 0 || hrProfessionalFeeRupees < 0
                || financeProfessionalFeeRupees < 0 || marketingProfessionalFeeRupees < 0
                || bankingProfessionalFeeRupees < 0) {
            throw new IllegalArgumentException("Certification fees cannot be negative.");
        }
        this.certifications = List.of(
                new Certification("CAA", "Certified AI Associate (CAA) – Basic Level", "BASIC LEVEL",
                        "Foundational AI ideas, everyday machine learning, data, prompts, and responsible use.",
                        List.of(
                                "What AI is, and where people use it day to day",
                                "Machine learning basics: training, prediction, and checking results",
                                "Data quality, features, and common problems in datasets",
                                "Writing prompts that produce useful, reliable answers",
                                "Responsible use, including bias, privacy, and when not to rely on AI"),
                        60, 90, 70, associateFeeRupees),
                new Certification("CAP", "Certified AI Professional (CAP) – Advanced Level", "ADVANCED LEVEL",
                        "Machine learning, deep learning, LLMs, RAG, AI agents, and responsible AI.",
                        List.of(
                                "Supervised and unsupervised machine learning, and how to evaluate models",
                                "Deep learning and neural network fundamentals",
                                "How large language models are built and applied",
                                "Retrieval-augmented generation (RAG) and grounding answers in source data",
                                "AI agents that plan work and use tools",
                                "Responsible AI controls for advanced systems"),
                        60, 90, 70, professionalFeeRupees),
                new Certification("CAIA", "Certified AI Architect (CAIA) – Professional Level", "PROFESSIONAL LEVEL",
                        "Professional certification for AI system design and architecture: enterprise architecture, LLM orchestration, agentic systems, RAG and GraphRAG, infrastructure, security, and production strategy.",
                        List.of(
                                "Enterprise architecture for AI platforms",
                                "Orchestrating large language models and multi-step workflows",
                                "Designing agentic systems and how work is handed off",
                                "RAG and GraphRAG for knowledge-heavy applications",
                                "Infrastructure, scaling, and running systems in production",
                                "Security, governance, and a production strategy"),
                        60, 90, 70, architectFeeRupees),
                new Certification("CGAS", "Certified Generative AI Specialist (CGAS)", "SPECIALIST LEVEL",
                        "Generative AI, large language models, prompt engineering, embeddings, RAG, fine-tuning, AI agents, and multimodal AI. Build and evaluate practical generative AI solutions.",
                        List.of(
                                "Generative AI fundamentals and large language model concepts",
                                "Prompt engineering and reliable model outputs",
                                "Embeddings, vector search, and retrieval-augmented generation",
                                "Fine-tuning and selecting models for a task",
                                "AI agents, tool calling, and multimodal AI",
                                "Evaluation and responsible AI"),
                        60, 90, 70, generativeAiSpecialistFeeRupees),
                new Certification("CAAIS", "Certified Agentic AI Specialist (CAAIS)", "SPECIALIST LEVEL",
                        "Design, evaluate, secure, and operate agentic AI systems that plan tasks, use tools, and coordinate workflows.",
                        List.of(
                                "Foundations of agentic AI and autonomous systems",
                                "LLM reasoning, planning, and task decomposition",
                                "AI agents, tools, function calling, and external integrations",
                                "Agent memory, context management, and RAG",
                                "Multi-agent systems and orchestration",
                                "Evaluation, security guardrails, and governance",
                                "Production deployment, monitoring, and reliability"),
                        60, 90, 70, agenticAiSpecialistFeeRupees),
                new Certification("CAAP", "Certified AI Accounting Professional (CAAP)", "PROFESSIONAL LEVEL",
                        "Apply AI to accounting workflows, financial statements, bookkeeping, invoicing, tax compliance, auditing, and fraud detection.",
                        List.of(
                                "AI fundamentals for accounting",
                                "Generative AI for bookkeeping and financial statements",
                                "Automated invoice and expense processing",
                                "AI for taxation and compliance",
                                "Fraud detection and AI-powered auditing",
                                "AI agents and RAG for accounting workflows",
                                "Responsible AI in accounting"),
                        60, 90, 70, accountingProfessionalFeeRupees),
                new Certification("CAHRP", "Certified AI-Powered HR Professional (CAHRP)", "PROFESSIONAL LEVEL",
                        "Apply AI responsibly across recruitment, employee support, people analytics, learning, workforce planning, and HR operations.",
                        List.of(
                                "AI foundations and generative AI prompting for HR",
                                "AI in recruitment, selection, onboarding, and performance management",
                                "Learning, talent, workforce planning, employee support, and total rewards",
                                "People analytics and predictive models",
                                "Bias, fairness, privacy, and responsible AI in HR",
                                "Legal compliance, governance, and AI adoption in HR"),
                        60, 90, 70, hrProfessionalFeeRupees),
                new Certification("CAIFP", "Certified AI Finance Professional (CAIFP)", "PROFESSIONAL LEVEL",
                        "Apply AI across financial planning, accounting, banking, investment, risk, fraud prevention, audit, and regulatory compliance.",
                        List.of(
                                "AI foundations and generative AI prompting for finance",
                                "AI in accounting, financial close, and financial planning and analysis",
                                "AI in banking, lending, investing, trading, and risk management",
                                "Fraud detection, anti-money laundering, audit, and financial controls",
                                "Model risk, governance, privacy, and financial regulation",
                                "AI adoption, agents, and the evolving finance role"),
                        60, 90, 70, financeProfessionalFeeRupees),
                new Certification("CAIMP", "Certified AI Marketing Professional (CAIMP)", "PROFESSIONAL LEVEL",
                        "Apply AI across marketing strategy, content, search, advertising, customer engagement, measurement, and responsible data use.",
                        List.of(
                                "AI foundations and generative AI prompting for marketing",
                                "AI for content, creative, brand, search, and answer engines",
                                "AI in advertising, personalization, customer data, and segmentation",
                                "AI for email, social media, and customer engagement",
                                "Experimentation, measurement, and marketing performance",
                                "Ethics, privacy, regulation, brand safety, and AI adoption"),
                        60, 90, 70, marketingProfessionalFeeRupees),
                new Certification("CAIBP", "Certified AI Banking Professional (CAIBP)", "PROFESSIONAL LEVEL",
                        "Apply AI across banking customer service, credit, fraud prevention, risk, compliance, and operations.",
                        List.of(
                                "AI foundations for banking",
                                "Generative AI and prompting for banking",
                                "AI in customer service and digital banking",
                                "AI in credit, lending, and underwriting",
                                "AI in fraud, payments, and financial crime",
                                "AI in risk management and treasury",
                                "AI in compliance, KYC, and regulatory reporting",
                                "AI in operations and process automation",
                                "Data, privacy, security, and model governance",
                                "AI adoption, agents, and the future banking role"),
                        60, 90, 70, bankingProfessionalFeeRupees));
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

    public record Certification(String code, String title, String levelLabel, String summary,
                                List<String> covered, int questionCount, int durationMinutes, int passPercent,
                                int feeRupees) {
        public int passingScore(int questionCount) {
            return (int) Math.ceil(questionCount * (passPercent / 100.0));
        }

        public long durationMillis() {
            return durationMinutes * 60_000L;
        }
    }
}
