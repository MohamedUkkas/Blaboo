package com.example.data

object PromptLibrary {
    val categories = listOf(
        "All",
        "Friendship",
        "Fun",
        "Personal",
        "Random",
        "Relationships",
        "School & College",
        "Funny",
        "Deep",
    )

    val curatedPrompts: List<QuestionPrompt> = listOf(
        // Friendship
        QuestionPrompt("f1", "What's your favorite memory we made together this year?", "Friendship"),
        QuestionPrompt("f2", "Describe me in exactly three words!", "Friendship"),
        QuestionPrompt("f3", "What's a green flag you immediately notice in a friend?", "Friendship"),
        QuestionPrompt("f4", "Who is the group chat MVP and why?", "Friendship"),
        QuestionPrompt("f5", "What's something you appreciate about me that you never said?", "Friendship"),
        // Fun
        QuestionPrompt("fun1", "What song has been living rent-free in your head all week?", "Fun"),
        QuestionPrompt("fun2", "If you won a weekend trip right now, where are we going?", "Fun"),
        QuestionPrompt("fun3", "Drop your most controversial food opinion.", "Fun"),
        QuestionPrompt("fun4", "What movie could you rewatch 100 times without getting bored?", "Fun"),
        QuestionPrompt("fun5", "Coffee, matcha, boba, or iced tea — pick one forever.", "Fun"),
        // Personal
        QuestionPrompt("p1", "What's a small habit that made your life way better?", "Personal"),
        QuestionPrompt("p2", "What's a goal you're quietly working toward right now?", "Personal"),
        QuestionPrompt("p3", "What's your ultimate comfort night routine?", "Personal"),
        QuestionPrompt("p4", "When do you feel most like yourself?", "Personal"),
        QuestionPrompt("p5", "What's one skill you really want to learn next year?", "Personal"),
        // Random
        QuestionPrompt("r1", "Would you rather have a rewind button or a pause button for life?", "Random"),
        QuestionPrompt("r2", "What's the weirdest dream you still remember clearly?", "Random"),
        QuestionPrompt("r3", "If your life had a theme song this month, what would it be?", "Random"),
        QuestionPrompt("r4", "What's a totally useless talent you're weirdly proud of?", "Random"),
        QuestionPrompt("r5", "What app on your phone gets way too much screen time?", "Random"),
        // Relationships
        QuestionPrompt("rel1", "What's the cutest non-cheesy green flag?", "Relationships"),
        QuestionPrompt("rel2", "Ideal first hangout: sunset walk, arcade, or cafe hopping?", "Relationships"),
        QuestionPrompt("rel3", "What makes someone instantly attractive without trying?", "Relationships"),
        QuestionPrompt("rel4", "Do you believe in right person, wrong timing?", "Relationships"),
        QuestionPrompt("rel5", "Best piece of relationship advice you've ever heard?", "Relationships"),
        // School & College
        QuestionPrompt("s1", "What class or project unexpectedly became your favorite?", "School & College"),
        QuestionPrompt("s2", "Early morning lecture survivor or late-night cramming legend?", "School & College"),
        QuestionPrompt("s3", "Best study playlist vibe: lo-fi, rain, or total silence?", "School & College"),
        QuestionPrompt("s4", "What's one tip you'd give to first-year students?", "School & College"),
        QuestionPrompt("s5", "Most iconic campus snack spot — spill the secret!", "School & College"),
        // Funny
        QuestionPrompt("fn1", "What's the most chaotic autocorrect text you've ever sent?", "Funny"),
        QuestionPrompt("fn2", "What's a totally harmless lie you told as a kid?", "Funny"),
        QuestionPrompt("fn3", "Rate your cooking skills from 'burnt toast' to 'master chef'.", "Funny"),
        QuestionPrompt("fn4", "What's the funniest screenshot in your camera roll right now?", "Funny"),
        QuestionPrompt("fn5", "If animals could talk, which one would be the rudest?", "Funny"),
        // Deep
        QuestionPrompt("d1", "What advice would you whisper to yourself three years ago?", "Deep"),
        QuestionPrompt("d2", "What kind of legacy or vibe do you hope people remember you for?", "Deep"),
        QuestionPrompt("d3", "What's something you recently unlearned that brought you peace?", "Deep"),
        QuestionPrompt("d4", "What's one question you wish people asked you more often?", "Deep"),
        QuestionPrompt("d5", "What does a genuinely good day look like for you?", "Deep"),
    )

    val reportReasons = listOf(
        "Harassment or bullying",
        "Spam or repeated drops",
        "Hate speech",
        "Threats or intimidation",
        "Self-harm concern",
        "Suspicious link or scam",
        "Other safety concern",
    )
}
