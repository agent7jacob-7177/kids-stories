package com.code7.kidsstories

import com.code7.kidsstories.content.ContentJson
import com.code7.kidsstories.content.Story

/**
 * An invented story on the snowy hill for tests (task 1984). The app bundles only two stories, and neither has the
 * snowy hill, its props (bell, carrot, scarf, snow pile, snowman, gift), a hidden friend that comes out of a pile, a
 * colour moment on a prop, or `{child}` lines. It is a copy of `tests/fixtures/stories/snow-fixture.json`, which the
 * app tests and the Python tests read; `SnowFixtureTest` fails when the two differ. It is never bundled in the app.
 */
object SnowFixture {
    const val ID = "snow-fixture"

    val story: Story by lazy { ContentJson.decodeFromString(Story.serializer(), JSON) }

    const val JSON = """
{
 "format": "kids-stories/0.1",
 "id": "snow-fixture",
 "title": "Snow Fixture",
 "pack": "family",
 "mode": "day",
 "setting": "snowy-hill",
 "theme": "A test story on the snowy hill: it keeps the help moments no other bundled story has.",
 "refrain": "A little surprise, just for you!",
 "cast": [
  "bo",
  "hazel",
  "luna"
 ],
 "start": "p1",
 "pages": [
  {
   "id": "p1",
   "scene": {
    "setting": "snowy-hill",
    "time": "day",
    "friends": [
     {
      "who": "bo",
      "spot": "left",
      "pose": "happy"
     },
     {
      "who": "hazel",
      "spot": "middle",
      "pose": "happy"
     },
     {
      "who": "luna",
      "spot": "right",
      "pose": "happy"
     }
    ],
    "props": [
     {
      "kind": "snowman",
      "count": 1
     },
     {
      "kind": "bell",
      "count": 3
     }
    ]
   },
   "text": "Bo and Hazel are building a snow friend for {child}. A little surprise, just for you!",
   "help": {
    "type": "count",
    "kind": "bell",
    "n": 3,
    "prompt": "How many shiny bells do you see?",
    "after": "Three bells! Jingle, jingle, jingle!"
   },
   "next": "p2"
  },
  {
   "id": "p2",
   "scene": {
    "setting": "snowy-hill",
    "time": "day",
    "friends": [
     {
      "who": "bo",
      "spot": "left",
      "pose": "happy"
     },
     {
      "who": "hazel",
      "spot": "right",
      "pose": "happy"
     },
     {
      "who": "luna",
      "spot": "hidden",
      "pose": "happy"
     }
    ],
    "props": [
     {
      "kind": "snow-pile",
      "count": 1
     }
    ]
   },
   "text": "Luna loves to jump in the snow. Now she is hiding!",
   "help": {
    "type": "find",
    "target": "luna",
    "hide_in": "snow-pile",
    "prompt": "Can you find Luna?",
    "after": "Peekaboo! Luna shakes the snow off her ears."
   },
   "next": "p3"
  },
  {
   "id": "p3",
   "scene": {
    "setting": "snowy-hill",
    "time": "day",
    "friends": [
     {
      "who": "bo",
      "spot": "left",
      "pose": "happy"
     },
     {
      "who": "hazel",
      "spot": "middle",
      "pose": "happy"
     },
     {
      "who": "luna",
      "spot": "right",
      "pose": "happy"
     }
    ],
    "props": [
     {
      "kind": "snowman",
      "count": 1
     }
    ]
   },
   "text": "The snow friend needs a cozy scarf and a nose. Who will help first?",
   "help": {
    "type": "choose",
    "prompt": "Who helps first?",
    "options": [
     {
      "who": "bo",
      "label": "Bo the bunny",
      "next": "p4a"
     },
     {
      "who": "hazel",
      "label": "Hazel the hedgehog",
      "next": "p4b"
     }
    ]
   }
  },
  {
   "id": "p4a",
   "scene": {
    "setting": "snowy-hill",
    "time": "day",
    "friends": [
     {
      "who": "bo",
      "spot": "left",
      "pose": "happy"
     },
     {
      "who": "luna",
      "spot": "middle",
      "pose": "happy"
     }
    ],
    "props": [
     {
      "kind": "snowman",
      "count": 1
     }
    ]
   },
   "text": "Bo pats the snow nice and smooth.",
   "help": {
    "type": "rub",
    "target": "snowman",
    "prompt": "Can you help Bo pat the snow friend?",
    "after": "The snow friend is round and smooth."
   },
   "next": "p5"
  },
  {
   "id": "p4b",
   "scene": {
    "setting": "snowy-hill",
    "time": "day",
    "friends": [
     {
      "who": "hazel",
      "spot": "left",
      "pose": "happy"
     },
     {
      "who": "luna",
      "spot": "middle",
      "pose": "happy"
     }
    ],
    "props": [
     {
      "kind": "snowman",
      "count": 1
     }
    ]
   },
   "text": "Hazel pats the snow nice and smooth. She hums a happy song.",
   "help": {
    "type": "rub",
    "target": "snowman",
    "prompt": "Can you help Hazel pat the snow friend?",
    "after": "The snow friend is round and smooth."
   },
   "next": "p5"
  },
  {
   "id": "p5",
   "scene": {
    "setting": "snowy-hill",
    "time": "day",
    "friends": [
     {
      "who": "bo",
      "spot": "left",
      "pose": "happy"
     },
     {
      "who": "hazel",
      "spot": "middle",
      "pose": "happy"
     },
     {
      "who": "luna",
      "spot": "right",
      "pose": "happy"
     }
    ],
    "props": [
     {
      "kind": "snowman",
      "count": 1
     },
     {
      "kind": "carrot",
      "count": 1
     }
    ]
   },
   "text": "Now for a bright orange nose. A little surprise, just for you!",
   "help": {
    "type": "drag",
    "item": "carrot",
    "to": "snowman",
    "prompt": "Can you give the snow friend a carrot nose?",
    "after": "Boop! What a happy snow friend."
   },
   "next": "p6"
  },
  {
   "id": "p6",
   "scene": {
    "setting": "snowy-hill",
    "time": "day",
    "friends": [
     {
      "who": "bo",
      "spot": "left",
      "pose": "happy"
     },
     {
      "who": "hazel",
      "spot": "middle",
      "pose": "happy"
     },
     {
      "who": "luna",
      "spot": "right",
      "pose": "happy"
     }
    ],
    "props": [
     {
      "kind": "snowman",
      "count": 1
     },
     {
      "kind": "scarf",
      "count": 1
     }
    ]
   },
   "text": "Now the scarf. Which color would {child} like?",
   "help": {
    "type": "color",
    "target": "scarf",
    "options": [
     "red",
     "blue",
     "green"
    ],
    "prompt": "Which color should the scarf be?",
    "after": "A {color} scarf, warm and cozy!"
   },
   "next": "p6b"
  },
  {
   "id": "p6b",
   "scene": {
    "setting": "snowy-hill",
    "time": "day",
    "friends": [
     {
      "who": "bo",
      "spot": "left",
      "pose": "happy"
     },
     {
      "who": "hazel",
      "spot": "middle",
      "pose": "happy"
     },
     {
      "who": "luna",
      "spot": "right",
      "pose": "happy"
     }
    ],
    "props": [
     {
      "kind": "snowman",
      "count": 1
     },
     {
      "kind": "scarf",
      "count": 1
     }
    ]
   },
   "text": "Let’s wrap the cozy scarf around the snow friend!",
   "help": {
    "type": "drag",
    "item": "scarf",
    "to": "snowman",
    "prompt": "Can you put the scarf on the snow friend?",
    "after": "So cozy! Now the snow friend is warm and bright."
   },
   "next": "p7"
  },
  {
   "id": "p7",
   "scene": {
    "setting": "snowy-hill",
    "time": "day",
    "friends": [
     {
      "who": "bo",
      "spot": "left",
      "pose": "happy"
     },
     {
      "who": "hazel",
      "spot": "middle",
      "pose": "happy"
     },
     {
      "who": "luna",
      "spot": "right",
      "pose": "happy"
     }
    ],
    "props": [
     {
      "kind": "gift",
      "count": 1
     },
     {
      "kind": "lantern",
      "count": 1
     },
     {
      "kind": "snowman",
      "count": 1
     }
    ]
   },
   "text": "They wrap a present for {child}. A little surprise, just for you!",
   "help": {
    "type": "choose",
    "prompt": "Who carries the gift to the window?",
    "options": [
     {
      "who": "bo",
      "label": "Bo the bunny",
      "next": "p8a"
     },
     {
      "who": "luna",
      "label": "Luna the wolf pup",
      "next": "p8b"
     }
    ]
   }
  },
  {
   "id": "p8a",
   "scene": {
    "setting": "snowy-hill",
    "time": "night",
    "friends": [
     {
      "who": "bo",
      "spot": "left",
      "pose": "happy"
     },
     {
      "who": "luna",
      "spot": "middle",
      "pose": "happy"
     }
    ],
    "props": [
     {
      "kind": "gift",
      "count": 1
     },
     {
      "kind": "lantern",
      "count": 1
     },
     {
      "kind": "snowman",
      "count": 1
     }
    ]
   },
   "text": "Night comes. Bo tiptoes to the little house with the present.",
   "help": {
    "type": "tap",
    "target": "gift",
    "prompt": "Can you tap the present?",
    "after": "Jingle! The present sparkles in the snow."
   },
   "next": "p9a"
  },
  {
   "id": "p8b",
   "scene": {
    "setting": "snowy-hill",
    "time": "night",
    "friends": [
     {
      "who": "hazel",
      "spot": "left",
      "pose": "happy"
     },
     {
      "who": "luna",
      "spot": "middle",
      "pose": "happy"
     }
    ],
    "props": [
     {
      "kind": "gift",
      "count": 1
     },
     {
      "kind": "lantern",
      "count": 1
     },
     {
      "kind": "snowman",
      "count": 1
     }
    ]
   },
   "text": "Night comes. Luna tiptoes to the little house with the present.",
   "help": {
    "type": "tap",
    "target": "gift",
    "prompt": "Can you tap the present?",
    "after": "Jingle! The present sparkles in the snow."
   },
   "next": "p9b"
  },
  {
   "id": "p9a",
   "scene": {
    "setting": "snowy-hill",
    "time": "night",
    "friends": [
     {
      "who": "bo",
      "spot": "left",
      "pose": "sleepy"
     },
     {
      "who": "luna",
      "spot": "middle",
      "pose": "sleepy"
     }
    ],
    "props": [
     {
      "kind": "gift",
      "count": 1
     },
     {
      "kind": "lantern",
      "count": 1
     },
     {
      "kind": "snowman",
      "count": 1
     }
    ]
   },
   "text": "Bo leaves the present by the glowing window. A little surprise, just for you!",
   "help": {
    "type": "rub",
    "target": "bo",
    "prompt": "Can you give Bo a gentle pat?",
    "after": "Bo whispers, “Happy winter, {child}! Good night!”"
   },
   "end": true
  },
  {
   "id": "p9b",
   "scene": {
    "setting": "snowy-hill",
    "time": "night",
    "friends": [
     {
      "who": "hazel",
      "spot": "left",
      "pose": "sleepy"
     },
     {
      "who": "luna",
      "spot": "middle",
      "pose": "sleepy"
     }
    ],
    "props": [
     {
      "kind": "gift",
      "count": 1
     },
     {
      "kind": "lantern",
      "count": 1
     },
     {
      "kind": "snowman",
      "count": 1
     }
    ]
   },
   "text": "Luna leaves the present by the glowing window. A little surprise, just for you!",
   "help": {
    "type": "rub",
    "target": "luna",
    "prompt": "Can you give Luna a gentle pat?",
    "after": "Luna gives a tiny “Awoo!” Happy winter, {child}!"
   },
   "end": true
  }
 ]
}
"""
}
