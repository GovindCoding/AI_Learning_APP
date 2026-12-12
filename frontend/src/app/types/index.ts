export interface Role {
  id: number;
  name: string;
}

export interface Badge {
  id: number;
  name: string;
  description: string;
  iconName: string;
  xpRequirement: number;
}

export interface InterestCategory {
  id: number;
  name: string;
  description?: string;
  categoryType: 'AI_LEARNING_TOPICS' | 'TECHNICAL_LEARNING_RESOURCES' | 'LEARNING_MODULES' | string;
  active: boolean;
  createdAt?: string;
}

export interface LearningProfile {
  id?: number;
  userId?: number;
  currentLevel: string;
  learningObjectives: string[];
  programmingExperience?: string;
  programmingLanguages?: string[];
  developmentExperience?: string;
  preferredLearningStyle?: string;
  dailyAvailability: string;
  preferredSchedule: string;
}

export interface User {
  id: number;
  username: string;
  firstName?: string;
  lastName?: string;
  email: string;
  level: number;
  xp: number;
  streak: number;
  currentStreak: number;
  maxStreak: number;
  onboardingDone: boolean;
  enabled?: boolean;
  emailVerified?: boolean;
  skillLevel?: string;
  background?: string;
  learningGoal?: string;
  hoursPerDay: number;
  learningStyle?: string;
  createdAt: string;
  roles: Role[];
  badges: Badge[];
  interests?: InterestCategory[];
  learningProfile?: LearningProfile;
}

export interface Roadmap {
  id: number;
  userId: number;
  skillLevel: string;
  background: string;
  goal: string;
  targetHoursPerDay: number;
  learningStyle: string;
  estimatedCompletionWeeks: number;
  createdAt: string;
}

export interface LearningNode {
  id: number;
  roadmapId: number;
  title: string;
  description: string;
  difficulty: string; // beginner, intermediate, advanced
  durationHours: number;
  status: 'NOT_STARTED' | 'IN_PROGRESS' | 'COMPLETED';
  quizScore?: number;
  completedAt?: string;
  sequenceOrder: number;
  parentNodeId?: number;
}

export type ModuleAccessType = 'FREE' | 'PAID' | 'PREMIUM' | 'COMING_SOON';

export interface LearningModule {
  id: number;
  phaseNumber: number;
  phaseName: string;
  title: string;
  description: string;
  category: string;
  subtopics?: string;
  difficultyLevel: 'ABSOLUTE_BEGINNER' | 'BEGINNER' | 'INTERMEDIATE' | 'ADVANCED' | string;
  accessType: ModuleAccessType | string;
  estimatedDuration: string;
  durationHours: number;
  prerequisites?: string;
  learningObjectives?: string;
  readingMaterial?: string;
  markdownContent?: string;
  practicalExercises?: string;
  handsOnAssignments?: string;
  miniProject?: string;
  assessmentSummary?: string;
  sequenceOrder: number;
  active: boolean;
  unlocked?: boolean;
}

export interface LearningPlan {
  id: number;
  userId: number;
  title: string;
  description: string;
  currentLevel: string;
  dailyAvailability: string;
  preferredSchedule: string;
  selectedInterests: string;
  startDate: string;
  targetCompletionDate: string;
  status: string;
  createdAt?: string;
}

export interface LearningProgressItem {
  id: number;
  userId: number;
  module: LearningModule;
  status: 'NOT_STARTED' | 'IN_PROGRESS' | 'COMPLETED' | string;
  progressPercentage: number;
  startedAt?: string;
  completedAt?: string;
  lastAccessedAt?: string;
}

export interface Quiz {
  id: number;
  nodeId: number;
  question: string;
  optionA: string;
  optionB: string;
  optionC: string;
  optionD: string;
  correctOption: 'A' | 'B' | 'C' | 'D';
}

export interface DailyLog {
  id: number;
  userId: number;
  logDate: string; // YYYY-MM-DD
  hoursLearned: number;
  nodesCompleted: number;
  xpGained: number;
  notes?: string;
}

export interface Tool {
  id: number;
  name: string;
  category: string;
  description: string;
  websiteLink: string;
  chatbotLink?: string;
  playgroundLink?: string;
  apiDocsLink?: string;
  pricing: 'FREE' | 'PAID' | 'FREEMIUM' | 'OPEN_SOURCE';
  features?: string; // Comma separated list
  tags?: string;
  popularityScore: number;
  communityRating: number;
  githubLink?: string;
  createdAt: string;
}

export interface NewsArticle {
  id: number;
  title: string;
  summary: string;
  aiSummary?: string;
  source: string;
  category: string;
  publishedDate: string;
  articleLink: string;
  tags?: string;
  createdAt: string;
  
  fullSummary?: string;
  author?: string;
  fetchedAt?: string;
  aiCompany?: string;
  relatedTools?: string;
  sentiment?: string;
  popularityScore?: number;
  trendingScore?: number;
  thumbnailImage?: string;
  articleImage?: string;
  language?: string;
  region?: string;
  aiInsights?: string;
  duplicateHash?: string;
  alternativeReferences?: string;
}

export type CyberSeverity = 'Critical' | 'High' | 'Medium' | 'Low' | 'Informational';

export type CyberThreatStatus =
  | 'CONFIRMED_INCIDENT'
  | 'CONFIRMED_ADVISORY'
  | 'EMERGING_THREAT'
  | 'THEORETICAL_RISK';

export interface CyberIncident {
  id: number;
  headline: string;
  summary: string;
  publishedAt: string;
  source: string;
  sourceUrl: string;
  threatCategory: string;
  affectedOrganization?: string;
  affectedIndustry?: string;
  affectedTechnology?: string;
  severity: CyberSeverity;
  aiRelated: boolean;
  aiAttackType?: string;
  threatStatus: CyberThreatStatus;
  cveIds?: string;
  cvssScore?: number;
  attackType?: string;
  attackVector?: string;
  affectedSystems?: string;
  iocs?: string;
  mitreTechniques?: string;
  defensiveActions?: string;
  attributionStatus?: string;
  tags?: string;
  createdAt?: string;
}

export interface AiThreatLandscapeItem {
  id: string;
  topic: string;
  status: 'CONFIRMED_INCIDENT' | 'EMERGING_THREAT' | 'THEORETICAL_RISK';
  severity: CyberSeverity;
  howAiChanges: string;
  evidenceSource: string;
  targetSystems: string;
  mitreRef: string;
  defensiveActions: string[];
}

export type DailyTaskType =
  | 'READ_DOCS'
  | 'WATCH_LESSON'
  | 'CONCEPT_STUDY'
  | 'PRACTICE_PROMPT'
  | 'WRITE_CODE'
  | 'EXERCISE'
  | 'MINI_PROJECT'
  | 'QUIZ'
  | 'REVISION';

export type DailyTaskStatus = 'PENDING' | 'IN_PROGRESS' | 'PAUSED' | 'COMPLETED' | 'RESCHEDULED';

export interface DailyLearningTask {
  id: number;
  userId: number;
  module: LearningModule;
  lessonId?: string;
  title: string;
  description: string;
  learningObjective?: string;
  taskType: DailyTaskType;
  difficultyLevel: string;
  estimatedDurationMinutes: number;
  prerequisites?: string;
  learningResources?: string;
  completionCriteria?: string;
  scheduledDate: string;
  status: DailyTaskStatus;
  sequenceOrder: number;
  startedAt?: string;
  completedAt?: string;
}

export interface DailyTaskSummary {
  todayGoalLabel: string;
  todayGoalMinutes: number;
  totalTodayTasks: number;
  completedTodayTasks: number;
  remainingTodayTasks: number;
  estimatedRemainingMinutesToday: number;
  dailyCompletionPercentage: number;
  currentStreak: number;
  weeklyCompletedTasks: number;
  weeklyMinutesStudied: number;
  overdueTaskCount: number;
  totalCompletedTasks: number;
  totalPendingTasks: number;
}

export type AssessmentQuestionType =
  | 'MCQ_SINGLE'
  | 'MCQ_MULTI'
  | 'TRUE_FALSE'
  | 'FILL_BLANK'
  | 'SHORT_ANSWER'
  | 'PRACTICAL'
  | 'SCENARIO';

export interface Assessment {
  id: number;
  module: LearningModule;
  title: string;
  description: string;
  assessmentType: string;
  passingPercentage: number;
  timeLimitMinutes: number;
  active: boolean;
}

export interface AssessmentQuestionItem {
  id: number;
  question: string;
  questionType: AssessmentQuestionType;
  options: string[];
  difficultyLevel: string;
  topic: string;
  marks: number;
}

export interface TopicBreakdownItem {
  topic: string;
  score: number;
  status: 'Strong' | 'Good' | 'Needs Improvement';
}

export interface QuestionReviewItem {
  questionId: number;
  question: string;
  questionType: AssessmentQuestionType;
  topic: string;
  submittedAnswer: string;
  correctAnswer: string;
  isCorrect: boolean;
  obtainedMarks: number;
  maxMarks: number;
  explanation?: string;
  feedback?: string;
}

export interface LearningRecommendation {
  id: number;
  userId: number;
  module?: LearningModule | null;
  topic: string;
  recommendationType: 'NEXT_MODULE' | 'BRIEF_REVISION' | 'EXTRA_PRACTICE' | 'REVISIT_LESSONS';
  reason: string;
  suggestedAction?: string;
  status: 'ACTIVE' | 'COMPLETED' | 'DISMISSED';
  createdAt: string;
}

export interface AssessmentResult {
  attemptId: number;
  assessmentId: number;
  assessmentTitle: string;
  moduleId: number;
  moduleTitle: string;
  score: number;
  totalQuestions: number;
  correctAnswers: number;
  incorrectAnswers: number;
  timeTakenSeconds: number;
  status: 'PASSED' | 'NEEDS_REVISION';
  band: 'STRONG' | 'GOOD' | 'PARTIAL' | 'REVISIT';
  topicBreakdown: TopicBreakdownItem[];
  weakTopics: string[];
  recommendationSummary: string;
  nextRecommendedModule?: LearningModule | null;
  recommendations: LearningRecommendation[];
  questionReviews: QuestionReviewItem[];
  attemptedAt: string;
}

export interface AssessmentAttemptSummary {
  id: number;
  assessment: Assessment;
  userId: number;
  score: number;
  totalQuestions: number;
  correctAnswers: number;
  timeTakenSeconds: number;
  status: string;
  band: string;
  topicBreakdownJson?: string;
  recommendationSummary?: string;
  attemptedAt: string;
}

export interface MentorConversation {
  id: number;
  userId: number;
  module?: LearningModule | null;
  title: string;
  createdAt: string;
  updatedAt: string;
}

export interface MentorMessage {
  id: number;
  role: 'user' | 'assistant';
  message: string;
  providerUsed?: string;
  modelUsed?: string;
  promptTokens?: number;
  completionTokens?: number;
  totalTokens?: number;
  estimatedCostUsd?: number;
  createdAt: string;
}

export interface MentorStatus {
  configured: boolean;
  activeProvider: string;
  activeModel: string;
  maxContextMessages: number;
  maxOutputTokens: number;
  rateLimitPerMinute: number;
  setupMessage: string;
}

export interface MentorChatResponse {
  conversation: MentorConversation;
  messages: MentorMessage[];
  latestMessage: MentorMessage;
  providerConfigured: boolean;
  providerStatus: MentorStatus;
  citations?: RagCitation[];
  knowledgeGrounded?: boolean;
  orchestration?: {
    workflowMode: string;
    primaryAgent: string;
    invokedAgents: string[];
    routingRationale: string;
  };
  detectedMisconception?: MisconceptionRecord | null;
  activeModes?: {
    interactionMode: string;
    teachingMode: string;
    preferredLanguage: string;
  };
  usage: {
    promptTokens: number;
    completionTokens: number;
    totalTokens: number;
    estimatedCostUsd: number;
  };
}

export interface CompanionPreference {
  id?: number;
  userId?: number;
  interactionMode: 'DIRECT' | 'SOCRATIC' | 'GUIDED' | 'PRACTICE';
  teachingMode: 'BEGINNER' | 'DETAILED' | 'PRACTICAL' | 'INTERVIEW' | 'EXPERT';
  preferredLanguage: 'EN' | 'HI' | 'MR';
  defaultCodingLanguage: string;
  revisionRemindersEnabled: boolean;
  voiceAutoSpeak: boolean;
  playbackSpeed: number;
}

export interface LearnerMemory {
  id: number;
  userId: number;
  memoryType: 'LEARNED_TOPIC' | 'STRUGGLE_TOPIC' | 'FAQ' | 'PREFERENCE' | 'MISCONCEPTION' | 'GOAL';
  topic: string;
  content: string;
  confidenceLevel: string;
  source: string;
  updatedAt: string;
}

export interface RagDocument {
  id: number;
  title: string;
  sourceType: string;
  collectionName: string;
  moduleId?: number | null;
  metadataTags?: string;
  approved: boolean;
  createdAt: string;
  updatedAt: string;
}

export interface RagCitation {
  documentId: number;
  documentTitle: string;
  sourceType: string;
  collectionName: string;
  sectionTitle: string;
  snippet: string;
  relevanceScore: number;
}

export interface MisconceptionRecord {
  id: number;
  userId: number;
  topic: string;
  misconceptionPattern: string;
  clarification: string;
  contrastingExample?: string;
  recommendedModuleId?: number | null;
  occurrenceCount: number;
  resolved: boolean;
  lastSeenAt: string;
}

export interface RevisionItem {
  id: number;
  userId: number;
  moduleId?: number | null;
  topic: string;
  questionFront: string;
  answerBack: string;
  easeFactor: number;
  intervalDays: number;
  repetitions: number;
  nextReviewDate: string;
  lastQualityScore: number;
}

export interface PlaygroundExercise {
  id: string;
  language: 'JAVA' | 'PYTHON' | 'JAVASCRIPT' | 'TYPESCRIPT' | 'SQL';
  title: string;
  description: string;
  expectedOutput: string;
  starterCode: string;
}

export interface GuidedProjectWithProgress {
  project: {
    id: number;
    slug: string;
    title: string;
    difficulty: string;
    techStack: string;
    objectives: string;
    prerequisites: string;
    architectureSummary: string;
    testingInstructions: string;
    evaluationCriteria: string;
  };
  milestones: string[];
  progress?: {
    id: number;
    currentMilestoneIndex: number;
    completedMilestonesJson: string;
    status: string;
    notes?: string;
  } | null;
}

export interface InterviewSessionItem {
  id: number;
  track: string;
  difficulty: string;
  currentQuestionIndex: number;
  questions: Array<{
    question: string;
    keywords: string;
    expectedSummary: string;
    followUp: string;
  }>;
  answers: Array<{
    question: string;
    followUp: string;
    answer: string;
    score: number;
    feedback: string;
    expectedSummary: string;
  }>;
  readinessScore: number;
  status: string;
}

export interface LearningInsights {
  topicsStudiedCount: number;
  topicsMasteredCount: number;
  averageAssessmentScore: number;
  knowledgeImprovementDelta: number;
  tasksCompletedCount: number;
  activeMisconceptionsCount: number;
  resolvedMisconceptionsCount: number;
  revisionMasteredCards: number;
  revisionDueToday: number;
  interviewReadinessBest: number;
  misconceptions: MisconceptionRecord[];
}
