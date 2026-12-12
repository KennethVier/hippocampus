// Original editorial collection. Rotate across themes so adjacent days vary.
const themes = [
  // Curiosity
  `A good question gives tomorrow’s reading a place to begin.
Follow the part of the diagram that makes you pause.
Wonder is a fine reason to open a book.
Which detail looks different on a second glance?
There is room in medicine for the question you nearly kept quiet.
A familiar word can still hold a surprise.
Let one puzzling sentence set the direction for a few minutes.
Look for the reason behind a name.
Even a small mystery deserves a little attention.
Try tracing one cause all the way to its effect.
An unexpected finding can open a better question.
Notice what changes when you turn the image around.
There is pleasure in finding the link between two chapters.
Ask what would happen if one small part changed.
A margin is a good home for a new question.
Leave a little space for surprise in a familiar subject.
See where a single thread of curiosity leads.
What makes this structure so well suited to its work?
Try looking at an old problem through a new specialty.
A question can be useful long before it has an answer.
Look closely at the exception that caught your eye.
Sometimes the most interesting word in a paragraph is “because.”
What would you like to see under a microscope?
Give yourself a moment to wonder before you look it up.
A diagram can start a conversation with the text.
The difference between two similar things is worth exploring.
Trace the journey hidden in a single arrow.
A fresh angle can bring a quiet detail into focus.
Notice the idea that keeps drawing you back.
Try asking why the sequence matters.
A thoughtful “how” can make a long chapter feel smaller.
Look for a pattern you could describe without the picture.
There is more than one way into a difficult idea.
What would you ask the person who drew this illustration?
Pick a surprising detail and give it a closer look.
A question shared with a classmate can grow in two directions.
Enjoy the moment when two separate ideas begin to fit.`,
  // Medical study
  `Imagine the path of one red cell through the heart.
Anatomy takes on meaning when you picture movement.
A pulse is an invitation to think about pressure and flow.
Try pairing a structure’s name with the job it does.
A careful sketch can bring the layers of a tissue into view.
Picture the joint in motion as you read its labels.
A pathway is easier to explore one turn at a time.
Follow a breath from the air to the bloodstream.
Notice how a small change in scale reveals a different story.
Give a familiar reflex a slow, thoughtful replay.
A single clinical sign can draw several subjects together.
Try translating one medical term into everyday words.
A cross section holds clues about what lies just beyond it.
Think about the work behind an ordinary heartbeat.
Let the axes of a graph guide your first look.
A cell membrane is a good place to ask what gets through.
Look for the landmarks that help you orient an image.
Pause at the point where anatomy meets physiology.
A movement you make every day has remarkable anatomy behind it.
Sketch the route before adding the names.
An ordinary meal raises wonderful questions about digestion.
Think about the balance behind a steady temperature.
Look at the tissue first, then zoom in on the cells.
The shape of a bone can tell you about the forces it meets.
Imagine explaining a lab result without abbreviations.
Find the relationship between two neighboring structures.
A single nerve branches into many opportunities to understand.
Look for the process behind the number on the chart.
Try describing a sound before giving it a name.
The kidneys offer a whole lesson in balance.
Consider what a healthy system does before exploring what can change.
A slide can reward a slow sweep from edge to center.
A timeline can bring a complicated history into focus.
Give the units beside a measurement some attention.
Notice how the body adjusts when a person stands up.
Explore the connection between a tiny receptor and a visible response.
Picture the work that goes into a single spoken word.`,
  // Consistency
  `One clear idea is a worthwhile aim for today.
Choose an opening question small enough to start comfortably.
You can return to a topic without starting the whole book again.
A brief review can fit into an imperfect day.
Make the next page easier to find when you come back.
A steady rhythm can have quiet days.
Begin with the material already in front of you.
You can build a routine around the time you actually have.
A short explanation in your own words counts as practice.
One well chosen example can anchor a study session.
Coming back after a gap is part of keeping a habit.
An ordinary afternoon is enough for meaningful practice.
Let today’s notes leave a useful clue for tomorrow.
A simple routine leaves more attention for the subject.
Choose a stopping point before you begin.
Make a little room for something you studied last week.
One carefully considered answer is time well spent.
A habit can change shape during a busy rotation.
Return to the basics whenever they would help.
Try beginning with one thing you remember unaided.
A few minutes with a diagram can be a complete session.
Start where your attention is available.
The questions you save can guide your next visit.
A small plan can survive a change of schedule.
Give one concept your attention from beginning to end.
There is value in returning to something almost familiar.
Keep the part of your routine that makes starting easier.
A single useful note can be enough to take away.
It is fine to make today’s plan shorter.
A regular pause to recall can bring reading to life.
Simple study habits leave room for complicated ideas.
Begin with one page you would like to understand better.
A quiet return to practice deserves recognition.
The best place to resume may be the last question you wrote.
Choose a pace you can live with on ordinary days.
An unfinished chapter can wait behind a well understood paragraph.
Small moments of concentration belong in your education too.`,
  // Resilience
  `A hard question tells you very little about your potential.
You can take another route through a difficult topic.
A rough morning leaves room for a gentler afternoon.
Needing help is an ordinary part of demanding work.
It is okay to begin again with a simpler example.
A difficult rotation can change what you have energy for.
There is courage in naming the part you find hard.
You can set a problem aside and still care about solving it.
An assessment captures one moment in a much longer education.
Give yourself the patience you would offer a struggling friend.
A confusing lecture can become a useful conversation.
Getting stuck is a good reason to change the scale of the task.
There is no deadline for feeling at home in a new subject.
You can feel uncertain and still ask a precise question.
A tough day deserves a realistic plan.
Sometimes another explanation is the kindest place to start.
It takes practice to come back to challenging material.
Leave room for the weight of a demanding week.
Asking for a demonstration can make an unfamiliar task less daunting.
A hard paragraph can be approached sentence by sentence.
One difficult encounter need not define your day.
It is reasonable to adjust your expectations when life changes.
A missed session does not erase your earlier work.
You are allowed to find this difficult.
When the whole subject feels heavy, pick one small corner.
A second perspective can help you find your footing.
You can ask for support before you feel overwhelmed.
Even an experienced learner needs time with unfamiliar material.
Find a manageable question inside the intimidating one.
Making a new plan is a useful response to a setback.
An honest pause can help you decide what you need.
You can revisit an uncomfortable question with someone you trust.
A challenging case can be shared with a teacher.
The effort behind a small step can be considerable.
Uncertainty is easier to carry in good company.
You have permission to change a study method that wears you out.
Take the next step when you have the room for it.`,
  // Mistakes
  `A missed answer gives you a specific place to look.
Try finding the first step where your reasoning changed course.
There is skill in revising an explanation.
A tempting alternative can teach you what distinguishes the right one.
Look at a correction with the curiosity of an investigator.
A wrong turn can reveal a missing landmark.
You can change your mind when the evidence changes.
Ask which clue would have helped you tell the options apart.
A correction deserves a little more attention than the score.
Try explaining why your first choice seemed reasonable.
What detail would you notice sooner next time?
A useful correction can fit in a single sentence.
Two similar names are a good reason to draw a comparison.
Separate a forgotten word from a misunderstood idea.
A surprising answer is worth checking against the source.
Let a difficult item point you toward a clearer example.
Correcting a diagram is part of learning to see it.
A guess can become a question worth exploring.
Trace the reasoning behind feedback at your own pace.
A small error in units can teach a lasting habit of checking.
It is possible to respect your effort and revise your answer.
A misconception becomes easier to examine once you can name it.
Think about which assumption you would test first.
A different answer may start with reading one word more closely.
Give yourself time to make sense of the explanation.
Reworking one example can be more useful than rushing to another.
Look for what your first explanation left out.
A thoughtful correction is a contribution to your future notes.
Knowing where a comparison breaks down is useful knowledge.
You can learn from a near miss without judging yourself.
Ask what would make the other choice true.
A correction can sharpen a question you already had.
Try redrawing the confusing part from a different angle.
A missed detail can guide your next careful observation.
Notice the reasoning you would keep as well as what you would change.
You can question feedback respectfully and check its source.
A revised idea is evidence that you were willing to think again.`,
  // Patience
  `Some ideas need several visits before they feel familiar.
Give a new term time to settle into your vocabulary.
Understanding can arrive in pieces.
There is no need to hurry past a good question.
A skill can feel awkward while it is taking shape.
Each view of a structure offers something different.
A complicated idea can unfold across several days.
Let your first sketch be rough.
A second reading can have a different purpose from the first.
It takes time to hear the differences between similar sounds.
A new specialty has its own language to grow into.
You can leave some connections for another day.
Give yourself time to move from recognition to explanation.
Familiarity with an image grows with careful looking.
A slow comparison can reveal a subtle distinction.
Complex reasoning often begins with a simple observation.
An idea can be useful before you can explain every detail.
Take the time you need to picture the sequence.
Your questions may become more precise before answers come easily.
You can practice one part of a skill at a time.
The first pass through a case can be about orientation.
A quiet stretch of learning can be hard to measure.
Leave space between reading a claim and accepting it.
There is no single pace for learning clinical reasoning.
Give the unfamiliar view as much care as the familiar one.
A paragraph that takes ten minutes can be worth all ten.
Learning to notice takes time of its own.
Some connections are clearer after a little distance.
It is fine to use a reference while building a mental picture.
A careful beginning can be satisfying in itself.
A skill practiced slowly still deserves to be called practice.
The vocabulary of medicine is built one encounter at a time.
You can let a difficult topic stay open for now.
A first attempt only needs to give you somewhere to begin.
Give each step in a mechanism room to make sense.
An unfinished idea can still be moving forward.
Let understanding grow at a human pace.`,
  // Rest
  `You can close the book while there is still more to learn.
A break needs no academic justification.
Your attention deserves moments of quiet.
A meal away from the screen can be part of a study day.
Make space for sleep in the plan you set for yourself.
You are allowed an evening without revision.
A walk can be a welcome change of focus.
Notice when you are reading the same line out of fatigue.
The next chapter will be there after a pause.
Your own wellbeing belongs in your plans for care.
There is time in a medical education for life outside medicine.
A moment to stretch can mark the end of a demanding task.
Rest is worthwhile even when the list is unfinished.
You can protect time for the people you care about.
A quieter day can be a deliberate choice.
Take a moment to notice how you are sitting.
It is okay to stop while you still have energy.
A little daylight can be a pleasant change from a page.
Leave room for something you enjoy beyond the syllabus.
A study plan can include an unhurried lunch.
You deserve the same consideration you bring to others.
A pause between topics gives you a chance to check in with yourself.
You can choose sleep over another set of questions.
A tired mind is asking for care.
Your free time can stay free.
Take a breath before deciding whether to continue.
You can put the notes away without resolving every question.
A demanding day may call for a shorter session.
Some days the most helpful plan includes a nap.
Time with a friend belongs in a full life.
Let your eyes rest on something in the distance.
It is fine to leave tomorrow’s work for tomorrow.
A comfortable study space is worth a few minutes of care.
Notice what helps you feel rested.
You can enjoy a break without turning it into a lesson.
A good stopping point can be the moment you need one.
Your needs still matter during exam season.`,
  // Confidence
  `An honest “I’m unsure” is a sound starting point.
Try saying the first part of your explanation aloud.
You can trust yourself to ask for clarification.
Knowing when to check a source is a clinical skill.
A clear explanation can use simple words.
Give yourself credit for the questions you are ready to ask.
You can take a moment to think before answering.
A voice can be quiet and still contribute something important.
There is confidence in describing exactly what you see.
You can offer a possibility and invite another view.
A careful answer can include uncertainty.
Try teaching one small idea to someone willing to listen.
You do not need a perfect sentence to share a useful thought.
Having a reference nearby is compatible with expertise.
You can be new here and still belong in the conversation.
The ability to explain your limits is a strength.
Let your reasons guide how certain you feel.
An observation is worth sharing even without a conclusion.
You can ask the question in your own words.
A considered second opinion is worth seeking.
Take a moment to name something you can explain comfortably.
You can contribute by listening closely and summarizing what you heard.
There is room for your perspective in a group discussion.
A thoughtful learner can disagree with a first impression.
It is reasonable to ask someone to slow down.
A concise answer can reflect careful thought.
You can check a fact before committing to a conclusion.
A small demonstration is a good place to find your voice.
Recognizing ambiguity is part of sound judgment.
You can practice speaking up in a low pressure setting.
Try describing what you know before listing what remains uncertain.
A well placed question can help the whole group.
You can respect expertise and still ask for the reasoning.
It takes judgment to know when to call a colleague.
Let the evidence set the boundaries of your answer.
Your explanation can sound like you.
There is strength in leaving room to revise a conclusion.`,
  // Compassion
  `Picture the person who might one day ask you to explain this.
A moment of listening can change the question you need to ask.
Plain language is a form of consideration.
A person’s story can give a symptom its context.
Consider what a new medical term might sound like to a worried family.
There is kindness in making space for another question.
Try explaining a procedure from the patient’s point of view.
A respectful introduction is a clinical skill worth practicing.
The details of daily life can matter as much as a diagnosis.
Listening for what matters to someone takes practice.
Imagine how you might check that an explanation made sense.
A little privacy can mean a great deal in a vulnerable moment.
A pause can give someone time to find the right words.
Think about the person who will read the instructions at home.
An unfamiliar room can feel different after a simple introduction.
Consider which words might make a conversation more welcoming.
The person in a case has a life beyond the presenting concern.
A question about comfort belongs beside a question about symptoms.
Notice the difference between hearing a story and finishing it for someone.
There is dignity in asking how someone prefers to be addressed.
A careful explanation can make room for a patient’s preferences.
Acknowledge the effort it can take to describe pain.
A gentle tone can accompany a precise question.
Consider what someone might need to know before an examination.
Curiosity about another person’s experience can deepen your understanding.
A familiar procedure may be someone else’s first.
Make room for a patient to describe what has changed in their own words.
An invitation to ask questions is worth practicing.
Think about how hearing, language or vision might shape an encounter.
A person can have priorities that do not appear in the case notes.
Compassion can begin with noticing who has yet to speak.
Imagine explaining the next step to someone who feels uncertain.
A thoughtful handover can carry a patient’s concerns forward.
A careful listener gives silence a little time.
Try replacing one piece of jargon with a familiar word.
Care includes respect for the answers people choose to give.
You can practice kindness in the way you speak about a case.`,
  // Purpose and teamwork
  `What drew you to healthcare in the first place?
A careful note can help the next person caring for a patient.
There are many ways to make a contribution in medicine.
Learning how colleagues work is part of learning how to care.
A clear handover begins with deciding what matters most.
Your reasons for studying medicine can grow and change.
Think of a teacher whose way of listening you admire.
A small act of clarity can help a whole team.
There is purpose in learning how to ask for help.
Think about the kind of colleague you would like to become.
A shared question can bring different professions together.
Consider how this idea might help you explain a choice.
A good example from a mentor is worth remembering.
Practicing precision is one way to care about future decisions.
A classmate’s explanation can offer a view you could not see alone.
There is a place for creativity in explaining science.
Consider whose expertise would help with today’s case.
A thoughtful summary can make complex information easier to share.
Learning to receive advice is part of working in a team.
Think about a small kindness you would like to carry into practice.
A reliable source is worth learning how to find.
It can be rewarding to help someone else find the missing step.
Medicine makes room for both close observation and broad questions.
A clear question can help a colleague give a useful answer.
What kind of conversation would you like a patient to remember?
Understanding a mechanism can help you explain why a choice matters.
The habit of checking details has a place beyond exams.
You can learn something about care from every member of a team.
A respectful correction can make learning safer for others.
There is value in noticing the work that happens between consultations.
A good team leaves room for someone to say they are unsure.
A useful explanation can travel from a seminar to a bedside.
Your education can include learning what others do well.
Consider the care behind a well prepared clinical space.
One way to honor a good teacher is to share an idea generously.
A thoughtful question today can become part of how you listen tomorrow.
Remember the ordinary moments of care that made this work meaningful to you.`,
].map(theme => theme.split('\n'))

export const dailyMessages: readonly string[] = themes[0].flatMap((_, i) => themes.map(theme => theme[i]))

export function inspirationFor(date: Date): string {
  // Use local calendar fields on a uniform day scale, independent of DST.
  const day = Date.UTC(date.getFullYear(), date.getMonth(), date.getDate()) / 86_400_000
  return dailyMessages[((day % dailyMessages.length) + dailyMessages.length) % dailyMessages.length]
}
