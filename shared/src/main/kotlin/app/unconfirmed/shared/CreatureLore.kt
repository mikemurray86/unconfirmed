package app.unconfirmed.shared

/**
 * More on a creature than its field-guide entry: its history, notable sightings and local color,
 * written to follow on from [Suspect.entry] without repeating it. The journal unlocks [paragraphs]
 * one rank at a time: see [loreFor].
 */
data class CreatureLore(val paragraphs: List<String>)

/** Lore for every creature in the game, cryptid or ordinary animal, by creature id. */
val CREATURE_LORE: Map<String, CreatureLore> = mapOf(
    "flathead-lake-monster" to CreatureLore(
        listOf(
            "The steamboat was the U.S. Grant, and the man at the wheel was Captain James C. Kerr. He" +
                " took the thing ahead of him for a log until it moved. Passengers saw it too, and it " +
                "sank out of sight when one of them fired a rifle at it.",
            "The Kootenai have their own stories of something in the lake. In 1955 a group of Polson " +
                "businessmen formed Big Fish Unlimited and offered cash for the biggest fish anyone could" +
                " land, and the sightings have kept coming ever since, a few every summer.",
            "Fishery scientists point out that the lake holds very big lake trout, and that a long, " +
                "dark log in a chop looks very like a back. The Flathead Lake Biological Station has " +
                "never found anything in its nets it couldn't name.",
        ),
    ),
    "ringdocus" to CreatureLore(
        listOf(
            "The man who shot it was a rancher named Israel Ammon Hutchins. Nobody could say what it " +
                "was, so he traded the body to a taxidermist, and the mount ended up in a " +
                "grocery-and-museum at Henrys Lake, Idaho, with a sign calling it a Ringdocus.",
            "It vanished from view around 1980. In 2007 Hutchins's grandson, Jack Kirby, traced it to" +
                " the Idaho Museum of Natural History and brought it home on loan to Ennis, where it's " +
                "now the Madison Valley History Museum's most popular exhibit.",
            "Cryptozoologists sometimes call it the shunka warak'in, from an Ioway name for a " +
                "dog-stealing beast, though the Ioway never lived near the Madison. Nobody has tested its" +
                " DNA. A hyena, a wolf hybrid and a mangy wolf have all been suggested.",
        ),
    ),
    "prairie-giant" to CreatureLore(
        listOf(
            "The winter of 1975 brought more than dead cattle to north-central Montana. Ranchers and " +
                "deputies reported lights over the fields, black helicopters with no markings, and tall, " +
                "hairy figures that walked upright across the snow.",
            "Captain Keith Wolverton of the Cascade County Sheriff's Office took the reports " +
                "seriously enough to investigate them, and in February 1976 the Associated Press carried " +
                "word that the sheriff was looking into \"hair-covered human-like creatures.\"",
            "Wolverton and the reporter Roberta Donovan wrote it all up in Mystery Stalks the " +
                "Prairie. By the summer of 1976 the sightings had faded, and none of it, the cattle or " +
                "the giants, was ever explained.",
        ),
    ),
    "blacktail-monster" to CreatureLore(
        listOf(
            "Nobody seems to have written the Blacktail Monster down. It's a story told on the bank, " +
                "between casts, usually by someone who heard it from someone's uncle.",
            "The tellings agree on very little except that it's long, it's dark, and it goes the " +
                "wrong way: upstream against the inflow, or across the pond when the wind is the other " +
                "way.",
            "A big brown trout, a muskrat's wake, or a waterlogged branch turning in an eddy would " +
                "explain most of it. But the kids at the derby still watch the middle of the pond when " +
                "they think nobody's looking.",
        ),
    ),
    "bigfoot" to CreatureLore(
        listOf(
            "The name comes from Bluff Creek, California. In 1958 Jerry Crew of Wallace Brothers " +
                "Logging brought a plaster cast of one of the prints to the Humboldt Times, and the " +
                "reporter Andrew Genzoli ran the story under a word the road crew had been using: " +
                "Bigfoot.",
            "In October 1967 Roger Patterson and Bob Gimlin filmed a dark, upright figure walking " +
                "away from them across a sandbar on the same creek. The film has been argued over ever " +
                "since. Two years later, Skamania County, Washington made it a crime to kill one.",
            "The Ape Canyon miners of 1924, the Navidad's Wild Woman of the 1830s and the Sasquatch " +
                "of the Salish peoples are all older still. No body, bone or tooth has ever been found, " +
                "and every hair sample tested so far has come back as bear, cow, human or something else " +
                "known.",
        ),
    ),
    "thunderbird" to CreatureLore(
        listOf(
            "Thunderbirds are older than any settler's report. For many Plains and Great Lakes " +
                "peoples they are great spirit-birds whose wingbeats make the thunder, the enemies of the" +
                " horned serpents under the water.",
            "On July 25, 1977, in Lawndale, Illinois, ten-year-old Marlon Lowe was said to have been " +
                "snatched up by one of two huge birds and carried a few feet before it dropped him. In " +
                "October 2002 the villages of Togiak and Manokotak in Alaska radioed warnings to keep " +
                "children indoors.",
            "Biologists who heard the Alaska witnesses suggested a Steller's sea eagle, a huge Asian " +
                "eagle that strays across the Bering Sea now and then, with a wingspan of up to eight " +
                "feet. Skeptics say the Lawndale birds were turkey vultures.",
        ),
    ),
    "cadborosaurus" to CreatureLore(
        listOf(
            "The name was coined in 1933 by Archie Wills, editor of the Victoria Daily Times, after a" +
                " run of sightings off Cadboro Bay. Caddy for short. Coast Salish peoples have carvings " +
                "and stories of something like it from long before.",
            "In 1937 whalers at Naden Harbour, in what is now Haida Gwaii, cut open a sperm whale and" +
                " found a ten-foot carcass with a camel-like head and a long body. It was photographed " +
                "and supposedly sent to a museum, and never seen again.",
            "In 1995 the oceanographers Paul LeBlond and Edward Bousfield gave it a scientific name, " +
                "Cadborosaurus willsi. Most zoologists think the Naden Harbour carcass was a fetal baleen" +
                " whale or a rotting basking shark, which loses its jaw and looks just like a long-necked" +
                " beast.",
        ),
    ),
    "batsquatch" to CreatureLore(
        listOf(
            "The witness was Brian Canfield, eighteen, driving home to Camp One near Lake Kapowsin " +
                "one April night in 1994, when his pickup died on the road. Something came down out of " +
                "the sky in front of the headlights.",
            "He said it stood in the road for a few minutes, with a wolf-like face, yellow eyes and " +
                "huge wings folded at its back, before it flew off toward Mount Rainier.",
            "C. R. Roberts wrote it up for the Tacoma News Tribune and said he could find no sign " +
                "Canfield was lying. There has never been a second witness as good, though the name " +
                "stuck.",
        ),
    ),
    "lake-chelan-monster" to CreatureLore(
        listOf(
            "On December 4, 1892, the New Orleans Daily Picayune ran \"An Amphibious Monster\": three" +
                " men on the shore of Lake Chelan said a creature came out of the water at them. Some " +
                "tellings put it near Stehekin, at the lake's north end.",
            "It had the legs and body of an alligator and the head and restless eyes of a serpent, " +
                "and in the wildest version it carried one of the men off into the air.",
            "Later stories gave it a Scottish origin, an egg smuggled out of Loch Ness by a \"Captain" +
                " Chelan\", but that's a tall tale on top of a tall tale. Chelan's waters are among the " +
                "deepest in the country, which has always been enough for a monster.",
        ),
    ),
    "gumberoo" to CreatureLore(
        listOf(
            "William T. Cox put the gumberoo in his 1910 catalogue of the logging camps' monsters, " +
                "along with the hidebehind and the squonk. It was said to live in hollow giant cedars and" +
                " sleep away the winter.",
            "Its hide was so tough and rubbery that a bullet bounced back at the man who fired it. " +
                "Cox wrote that one was killed only when a forest fire swept through and it went up with " +
                "a terrible stink of burning rubber.",
            "Nobody believed in it, not really. Fearsome critters were for telling to the new man in " +
                "camp, and the bigger the lie the better the bunkhouse liked it.",
        ),
    ),
    "tahoe-tessie" to CreatureLore(
        listOf(
            "The name was given in the 1980s and caught on with a 1985 children's book. The sightings" +
                " go back to the nineteenth century: something long and dark under the clear water, often" +
                " around Cave Rock.",
            "Cave Rock is sacred to the Washoe, whose stories tell of the Water Babies in the lake. " +
                "Some think the monster began with settlers half-hearing those stories.",
            "In the 1980s a UC Davis researcher suggested a giant sturgeon, and the limnologist " +
                "Charles Goldman pointed out that wind on Tahoe sets up long, rolling standing waves. A " +
                "camera survey of the lake bed found no monster, only cold, clear water and old wrecks.",
        ),
    ),
    "dark-watchers" to CreatureLore(
        listOf(
            "The Chumash and Salinan peoples are said to have told of figures on the Santa Lucia " +
                "ridges long before any settler. Spanish vaqueros called them los Vigilantes Oscuros.",
            "Robinson Jeffers put them in a poem in 1937, and John Steinbeck in his story \"Flight\"," +
                " the next year: the dark watchers on the high ridges, whom a sensible boy doesn't look " +
                "at and doesn't mention.",
            "One explanation is the Brocken spectre: a walker's own shadow cast huge on mist or cloud" +
                " below the ridge, with a halo round the head. But Big Sur folk say they've seen them on " +
                "clear days too.",
        ),
    ),
    "fresno-nightcrawler" to CreatureLore(
        listOf(
            "The first footage came from a security camera a man had put up outside his garage in " +
                "southeast Fresno, to find out why his dogs kept barking at night. He took it to " +
                "Univision, and the name came from the broadcast.",
            "In 2011 a second clip surfaced, said to be from Yosemite Lakes Park, a few miles north: " +
                "two of them, walking side by side across the grass, white legs and hardly any body at " +
                "all.",
            "In 2012 the video-effects artist Captain Disillusion showed how easily the effect could " +
                "be made with a puppet and some editing. The Fresno nightcrawlers have been on T-shirts " +
                "and in museums ever since.",
        ),
    ),
    "billiwhack-monster" to CreatureLore(
        listOf(
            "The dairy was August Rubel's, built in the 1920s and once the biggest in Ventura County." +
                " Rubel's prize bull, Prince Aggie, died soon after he bought it, and the dairy never " +
                "paid.",
            "Rubel died in the Second World War, and the empty buildings in Aliso Canyon became the " +
                "place to go and scare each other. The stories had the creature throwing rocks at cars on" +
                " the canyon road.",
            "Local papers wrote it up in the 1960s, and one theory had it as the result of secret " +
                "wartime experiments at the dairy. There's no record of any such thing, only a lonely " +
                "canyon and a great many teenagers.",
        ),
    ),
    "jackalope" to CreatureLore(
        listOf(
            "Douglas Herrick and his brother Ralph were hunters and taxidermists. The story goes that" +
                " in 1932 they set a pair of deer antlers on a jackrabbit's carcass as a joke, and a " +
                "hotel in Douglas bought it to hang over the bar.",
            "Douglas has a giant jackalope statue on its main street and once sold jackalope hunting " +
                "licenses, valid only between midnight and 2 a.m. on June 31, for anyone with an IQ above" +
                " 50 but below 72.",
            "There may be something real behind the joke. In 1933 Richard Shope showed that rabbits " +
                "infected with a papillomavirus grow horn-like warts on their heads, and the virus he " +
                "found opened the way to the first vaccines against human cancers.",
        ),
    ),
    "smetty" to CreatureLore(
        listOf(
            "Lake De Smet formed where coal seams burned underground and the ground fell in. The lake" +
                " is named for Father Pierre-Jean De Smet, the Jesuit missionary, who some say saw the " +
                "monster himself.",
            "In 1892 three ranchers reported \"an enormous shadow which closely resembled a sea " +
                "serpent\". In 1924 Frank Krout saw something like \"a wet bay mare\" rise in the middle " +
                "of the lake.",
            "The man who caught it was said to be named Cole, from the Sheridan Flour Company, who " +
                "fought it for ten hours. The carcass exploded on the shore and scattered all over the " +
                "beach, which is a fine story and a convenient end to the evidence.",
        ),
    ),
    "wimpus" to CreatureLore(
        listOf(
            "The Sheridan Post ran the story in July 1915. The angler who landed it went unnamed, and" +
                " the wimpus was put on show at the Mint Saloon, where it drew a crowd.",
            "Some felt a saloon was the wrong place to judge a new species, and it was moved to the " +
                "zoo in Pioneer Park. The paper suggested that, once it was tamed, it might make a " +
                "lapdog.",
            "It was probably a joke from the start, or a big, ugly catfish touched up for the " +
                "occasion. Nobody recorded what became of it.",
        ),
    ),
    "lake-worth-monster" to CreatureLore(
        listOf(
            "Jim Marrs broke the story in the Fort Worth Star-Telegram on July 10, 1969: \"Fishy " +
                "Man-Goat Terrifies Couples Parked at Lake Worth.\" Within a night or two, hundreds of " +
                "people were driving out with guns and flashlights.",
            "That autumn Sallie Ann Clarke of Benbrook published The Lake Worth Monster of Greer " +
                "Island, a book she admitted mixed fact and fiction. Then, she said, she saw the thing " +
                "herself, three times.",
            "A blurry Polaroid by Allen Plaster is the only picture. The Fort Worth Nature Center and" +
                " Refuge, which now includes Greer Island, holds a Lake Worth Monster Bash every year.",
        ),
    ),
    "red-ghost" to CreatureLore(
        listOf(
            "In 1883 two women were alone in a ranch house near Eagle Creek when one went out for " +
                "water. The other heard a scream, and looked out to see a huge reddish animal galloping " +
                "off with something on its back. The first woman was found trampled.",
            "For ten years it was seen across eastern Arizona, and some said it killed a grizzly. A " +
                "party of miners claimed to have shot at it and seen something fall from its back: a " +
                "skull with skin and hair still on it.",
            "In 1893 a farmer, Mizoo Hastings, found a camel eating in his garden and shot it. Its " +
                "back was scarred from rawhide straps. It was one of the camels the Army had brought over" +
                " in the 1850s and turned loose when the Camel Corps was disbanded.",
        ),
    ),
    "cactus-cat" to CreatureLore(
        listOf(
            "William T. Cox put it in print in 1910, in Fearsome Creatures of the Lumberwoods, a field guide " +
                "to the animals lumberjacks told greenhorns about. He called it \"particularly abundant between " +
                "Prescott and Tucson\".",
            "It works a circuit, slashing one giant cactus after another. By the time it's back at the first, " +
                "days later, the sap has turned to drink. Cox has it \"fiddling drunk\" and waltzing off in the " +
                "moonlight, rasping its blades together. A later telling says it flogs anyone who steals from it.",
            "Bobcats really do live among the saguaros, and have been photographed sitting on top of them, " +
                "spines and all. Their screams in the breeding season have sent plenty of campers home. " +
                "None of them has been found drunk.",
        ),
    ),
    "chupacabra" to CreatureLore(
        listOf(
            "The first report came from Canóvanas, Puerto Rico, in August 1995. Madelyne Tolentino " +
                "described a creature with spines down its back and big dark eyes, and the island's " +
                "newspapers did the rest.",
            "Within two years it had spread to Mexico, Florida and Texas, where the goat-sucker took " +
                "on a new shape: a hairless, grey, dog-like thing found dead by the roadside or shot near" +
                " a chicken house.",
            "The investigator Benjamin Radford traced Tolentino's description to the alien in the " +
                "film Species, which she had just seen. The Texas chupacabras that have been tested have " +
                "nearly all been coyotes or dogs with severe mange.",
        ),
    ),
    "winged-monster" to CreatureLore(
        listOf(
            "The Tombstone Epitaph story of April 26, 1890 told of two ranchers who chased a winged " +
                "creature across the desert on horseback and shot it: smooth skin, no feathers and " +
                "enormous wings. No photograph from the time has ever been found.",
            "In January 1976 the Rio Grande Valley had a flap of its own. Alverico Guajardo of " +
                "Brownsville said something struck his trailer, and Armando Grimaldo of Raymondville said" +
                " a bat-winged thing with a monkey-like face clawed at him in his yard. A McAllen radio " +
                "station offered \$1,000 for it, alive.",
            "Wildlife experts at the time suggested a wood stork or a great blue heron, both big " +
                "enough to startle anyone at night. The reward was never claimed.",
        ),
    ),
    "mogollon-monster" to CreatureLore(
        listOf(
            "The earliest account is said to be I. W. Stevens's, in the Williams News on May 23, " +
                "1903: a hairy figure with long white hair and a matted beard down to its knees, near the" +
                " Grand Canyon, threatening him with a club.",
            "Its fame came from scout camps on the Rim. Don Davis, a scout in the 1940s, described a " +
                "huge figure with deep-set eyes at the edge of his camp, and generations of scouts have " +
                "told it to each other since.",
            "Arizona Highways put it plainly: neither hide nor hair has ever been found. Black bears " +
                "are common on the Rim, and so are elk, which scream in the rut.",
        ),
    ),
    "jersey-devil" to CreatureLore(
        listOf(
            "Mother Leeds is said to have cursed her thirteenth child before it was born, and the " +
                "child changed into the Devil and flew up the chimney. The Pine Barrens have told it ever" +
                " since.",
            "In the week of January 16, 1909, it was reported all across South Jersey and over the " +
                "river into Philadelphia: hoofprints on rooftops in the snow, trolleys running with armed" +
                " guards, schools and mills closed.",
            "Historians James McCloy and Ray Miller tied the name to the Leeds family of Burlington: " +
                "Daniel Leeds, an almanac-maker the Quakers condemned, and his son Titan, whom Benjamin " +
                "Franklin mocked in print. \"Leeds Devil\" may have begun as an insult.",
        ),
    ),
    "mothman" to CreatureLore(
        listOf(
            "On the night of November 15, 1966, two young couples driving past the TNT area outside " +
                "Point Pleasant saw a tall, grey, winged thing with red eyes in their headlights. It " +
                "followed their car at speed, they said, down Route 62.",
            "The Point Pleasant Register ran it the next day, and over the following year more than a" +
                " hundred people reported it. On December 15, 1967, the Silver Bridge collapsed into the " +
                "Ohio at rush hour and forty-six people died. Some say Mothman was a warning.",
            "Robert L. Smith, a wildlife biologist at West Virginia University, said at the time that" +
                " a sandhill crane, wandering off its migration, would explain it. The town now has a " +
                "Mothman statue, a museum and a festival every September.",
        ),
    ),
    "van-meter-visitor" to CreatureLore(
        listOf(
            "The Des Moines Daily News broke the story in October 1903. One man was woken by a light in his " +
                "window and fired five shots at what was behind it. A cashier guarding the bank shot at it " +
                "through the front window and broke the glass. Neither seemed to bother it.",
            "Another witness watched it climb down a telephone pole \"after the manner of a parrot, using its " +
                "huge beak\". It ended at an abandoned coal mine, where two of them, one smaller, came up " +
                "the shaft, were fired on by a crowd, and went back down. The town barricaded the mine.",
            "Within days the Des Moines Daily Capitol was printing letters from townspeople who called it " +
                "all made up, and a local man may well have invented it for the paper. Van Meter has " +
                "forgiven the story since, and holds a festival for its Visitor every year.",
        ),
    ),
    "flying-serpent" to CreatureLore(
        listOf(
            "Newspapers of the 1800s loved a sky serpent, and ran them from California to the Midwest. " +
                "Iowa's is credited to the Bedford Times-Independent in August 1887. Only one witness is " +
                "named in the retellings. It landed in a cornfield with a thud, and nobody was inclined " +
                "to take a closer look.",
            "The Nebraska writer Mari Sandoz told of one that hung over a Missouri River steamboat in " +
                "the hard times of 1857 and 1858. She gave no source. A later writer went looking for " +
                "one and found nothing, and a Nebraska folklorist they asked had never heard of it.",
            "There are real snakes that take to the air. The paradise tree snake of Southeast Asia " +
                "flattens its body, jumps from a branch and glides, writhing the whole way down. It's " +
                "about as thick as a finger, and none has ever been found near Bedford.",
        ),
    ),
    "stansbury-island-monster" to CreatureLore(
        listOf(
            "The Pittsburgh Press ran it on September 3, 1903, under \"Prehistoric Monster\", and credited " +
                "a Denver paper's man in Salt Lake City. One hunter put it at fifty feet long. The other " +
                "measured its tracks and said sixty-five. They gave its wings a hundred feet from tip to tip.",
            "It had a cave on the island, they said. After dark they heard its wings as it came home, and " +
                "once it was carrying a horse. A later retelling says they shot at it, and that the bullets " +
                "bounced off the salt.",
            "The Great Salt Lake can be several times saltier than the sea, and salt does crust on anything " +
                "left in it. No fish live in the open lake. The biggest wings over it belong to American " +
                "white pelicans, which are nine feet across and very bright in the sun.",
        ),
    ),
    "ogua" to CreatureLore(
        listOf(
            "The name is said to come from the Lenape or the Shawnee. The tellings put it in more " +
                "than one river: the Potomac, but also the Monongahela up toward Pittsburgh.",
            "A letter from the 1700s, said to be in West Virginia University's manuscripts, describes" +
                " something like a turtle with two heads dragging a deer into the water. Nobody has " +
                "published the letter.",
            "The likeliest animal is a big alligator snapping turtle, which can pass two hundred " +
                "pounds, or an ordinary snapper bigger than anyone expected. Two heads are harder to " +
                "explain.",
        ),
    ),
    "flatwoods-monster" to CreatureLore(
        listOf(
            "It was September 12, 1952. The boys saw a light come down over the hill and went up with" +
                " Kathleen May and a National Guardsman, Eugene Lemon, to look. Their flashlight found a " +
                "pair of glowing eyes, and then the rest of it.",
            "Several of the party were sick afterward, with irritated throats and swollen faces, and " +
                "they blamed a sickening mist. The sheriff found nothing on the hill but tracks in the " +
                "grass and the smell.",
            "In 2000 the investigator Joe Nickell argued that the light was a meteor seen across " +
                "three states that night, the eyes a barn owl on a branch, and the hood and body the " +
                "shadows round it.",
        ),
    ),
    "grafton-monster" to CreatureLore(
        listOf(
            "The reporter was Robert Cockrell of the Grafton Sentinel, driving River Road beside the " +
                "Tygart Valley River at about eleven at night in June 1964. Two days later he wrote it up" +
                " in his own paper.",
            "The town turned out to hunt it. Over twenty calls came in that month, and teenage " +
                "monster-hunting parties searched the riverbank at night.",
            "Three days after the first story, the Sentinel suggested one sighting had been a man " +
                "pushing a loaded handcart. Nothing was ever found, but Grafton marked the sixtieth " +
                "anniversary in 2024.",
        ),
    ),
    "sheepsquatch" to CreatureLore(
        listOf(
            "Some say the first West Virginia stories of a white, woolly beast were collected by the " +
                "folklorist Ruth Ann Musick in the 1960s. The name is much newer, from the 1990s.",
            "In 1994 a former Navy man said he watched it come down to a creek in Boone County to " +
                "drink, and that same year two children said they saw it from their yard. A run of " +
                "sightings followed.",
            "Kurt McCoy gathered the state's white monsters, Sheepsquatch among them, into a book. A " +
                "big, pale dog, a feral ram or a bear with a skin disease could each account for some of " +
                "them.",
        ),
    ),
    "snallygaster" to CreatureLore(
        listOf(
            "The scare began in February 1909 with a letter in the Middletown Valley Register, from " +
                "T. C. Harbaugh of Casstown, Ohio, warning of a giant monster heading for Maryland. The " +
                "Register soon had it carrying off a man and draining his blood.",
            "Some historians think the stories were meant to keep outsiders off the back roads. The " +
                "name is said to come from the Pennsylvania Dutch Schneller Geist, a \"quick spirit\".",
            "In December 1932 the Hagerstown Morning Herald reported its death: lured to a moonshine " +
                "still in Frog Hollow, it was overcome by the fumes and drowned in the vat.",
        ),
    ),
    "dwayyo" to CreatureLore(
        listOf(
            "The man who fought it, according to the police report, was John Becker of Fern Rock " +
                "Road, at the end of November 1965. He said it was six feet tall, covered in black fur, " +
                "and stood up like a man.",
            "The Frederick News-Post took it up. A man said he had one in his basement. Then the " +
                "police couldn't find a John Becker anywhere in the county, or a basement with a monster " +
                "in it.",
            "The sightings stopped when somebody posted the paper a dog license for the Dwayyo, made " +
                "out to Mr. Becker. A few people still report something strange just outside Gambrill " +
                "State Park.",
        ),
    ),
    "snarly-yow" to CreatureLore(
        listOf(
            "The Snarly Yow is old: it was already a South Mountain legend when Madeleine Vinton " +
                "Dahlgren, who summered there, collected the mountain's tales in 1882.",
            "The mountain had other ghosts by then. The battle of South Mountain was fought along its" +
                " gaps in September 1862, and the old National Pike carried drovers and wagons over the " +
                "top at all hours.",
            "Black dogs haunt roads all over the British Isles, from Black Shuck to the barghest, and" +
                " the settlers of the Maryland mountains brought them along.",
        ),
    ),
    "lizard-man" to CreatureLore(
        listOf(
            "Christopher Davis was seventeen, on his way home from the McDonald's in Camden at about " +
                "two in the morning, when he had a flat on Browntown Road. He said the thing came out of " +
                "the swamp at him and got on the roof of his car as he drove off.",
            "Sheriff Liston Truesdale of Lee County took the reports, and that summer the town of " +
                "Bishopville drew reporters from all over the country. A local radio station offered a " +
                "million dollars for it, captured alive.",
            "Skeptics, Benjamin Radford among them, say the details of Davis's story didn't hold up. " +
                "A biologist suggested a fox, or a drunk. Lee County still sells Lizard Man T-shirts.",
        ),
    ),
    "squonk" to CreatureLore(
        listOf(
            "Cox placed the squonk in the hemlock country of northern Pennsylvania and reported it " +
                "was seldom seen after dusk, when its misery would be at its worst.",
            "The story Cox tells is of J. P. Wentling, who caught a squonk by mimicking its weeping " +
                "and carried it home in a sack. On the way, the sack went light. When he looked inside " +
                "there was only a puddle of tears and bubbles.",
            "Jorge Luis Borges put the squonk in The Book of Imaginary Beings, and Genesis named a " +
                "song after it in 1976.",
        ),
    ),
    "hodag" to CreatureLore(
        listOf(
            "The New North, Rhinelander's newspaper, ran the first capture on October 28, 1893. The hunters " +
                "went in with rifles and a squirt gun full of poisoned water, and in the end piled birch " +
                "bark round the beast and used dynamite. Its claws, the paper said, were red hot.",
            "In 1896 Eugene Shepard, a timber cruiser and practical joker, said he'd taken one alive with " +
                "chloroform, and showed it at the first Oneida County fair. It was carved wood and ox hide, " +
                "worked by wires in poor light. The growls came from his sons, or from a dog, depending on " +
                "who's telling it.",
            "The story goes that he owned up when the Smithsonian took an interest. Rhinelander kept the " +
                "Hodag anyway: it's the town's emblem and the high school's mascot. Some say it eats nothing " +
                "but white bulldogs, and only on Sundays.",
        ),
    ),
    "beast-of-busco" to CreatureLore(
        listOf(
            "The lake belonged to Oscar Fulk, who said he'd seen it in 1898, so the turtle was called Oscar too. " +
                "\"The Beast of Busco\" was a Fort Wayne newspaper columnist's name for it. When the wire services " +
                "ran the story in 1949, so many people came to look that the state police had to direct traffic.",
            "Gale Harris, who owned the farm by then, tried nearly everything. A diver turned up with the wrong " +
                "equipment. A female turtle was put in to tempt it. He pumped the lake almost dry, and then the " +
                "dam broke and let the water back in.",
            "A photographer from Life took 299 pictures, and none of them could be used. Common snapping turtles " +
                "seldom pass forty pounds. Alligator snappers can pass two hundred, but they're very rare in " +
                "Indiana. Churubusco calls itself Turtle Town, and holds Turtle Days every June.",
        ),
    ),
    "creature-of-the-cumberlands" to CreatureLore(
        listOf(
            "Two scouts met it on Cove Creek, fifteen miles into the mountains, two years before Tennessee was " +
                "a state. It stood and faced them for about three minutes \"in a daring posture\". When one of them " +
                "struck at it with a sword, it jumped eight feet and came down on the same spot.",
            "Then it spat out something red and backed off into a laurel thicket, \"turning around often as if it " +
                "intended to fight\". That year the story ran in three Philadelphia papers, and got as far as " +
                "Belfast in Ireland and Derby in England.",
            "It may have been a big bird. A frightened vulture will throw up its last meal, and that could be the " +
                "red. A crested caracara has been suggested too, though it would have been a long way from home. " +
                "Neither has scales on its body, and nobody has reported the creature since.",
        ),
    ),
    "white-thang" to CreatureLore(
        listOf(
            "The spelling is how the name is said. People in Etowah County place the stories in the 1930s and 1940s, " +
                "but they were passed down in families, and nobody has found a newspaper report from the time.",
            "In Winston County they tell of a man who sat down against a tree and fell asleep. Toward sunrise he " +
                "woke to find it lying beside him, looking at him: pale, bushy and something like a lion, with a " +
                "great bush of hair on the end of its tail. It did him no harm.",
            "Others swear it's seven or eight feet tall and walks upright, like a Bigfoot gone white. The scream is " +
                "the part they agree on: like a woman, a crying baby or a panther. It follows people, watches them, " +
                "and is gone. It may be more than one animal, or none.",
        ),
    ),
    "slide-rock-bolter" to CreatureLore(
        listOf(
            "It comes from Fearsome Creatures of the Lumberwoods, a book of lumber-camp tales that William T. Cox, a " +
                "forester, published in 1910. He found it only where the slopes are steeper than 45 degrees. The " +
                "Squonk is in the same book.",
            "Its tail is a divided flipper with great grab-hooks, which it fastens over the crest of a ridge. When a " +
                "tourist comes along below, it lifts its tail and comes down \"like a toboggan\", drooling grease to " +
                "go faster. It's going so fast by the bottom that it shoots straight up the next slope.",
            "A forest ranger dressed a dummy tourist in a Norfolk jacket, gave it a guidebook to Colorado and " +
                "packed it with explosives. The Bolter took it. The blast \"flattened half the buildings in Rico, " +
                "which were never rebuilt\". People draw it as a whale or a fish, but the book never says it's either.",
        ),
    ),
    "glawackus" to CreatureLore(
        listOf(
            "The Hartford papers had it from the middle of January 1939: a strange animal \"giving blood curdling " +
                "yells at night\" round Glastonbury. A newspaperman made up the name, from Glastonbury, \"wacky\" " +
                "and a Latin ending to make it sound official. A radio host said a Connecticut scientist had named it.",
            "About two hundred people went into the woods to look, and an archer had a try. One witness saw a black, " +
                "powerful beast. Another said it was three feet long, tawny, and had a cat's head. The Courant " +
                "suggested dividing all estimates of size by four.",
            "That winter somebody put a bill before the legislature to make Glastonbury a Glawackus sanctuary. " +
                "Plaster casts of its tracks were later put down to a bobcat. In 1941 a hunter turned in a big cat " +
                "for the five-dollar reward, and was told it was a cat. Hartford's soccer team has a Glawackus for a mascot.",
        ),
    ),
    "selbyville-swamp-monster" to CreatureLore(
        listOf(
            "The story goes that two men were hunting raccoons in Delaware's Great Cypress Swamp in the 1920s when " +
                "their dogs stopped dead and something screamed. They backed out, and something large and heavy came " +
                "along behind them. In 1930 the swamp caught fire, burned for months, and got its other name: the Burnt Swamp.",
            "In 1964 the local newspaper needed a story. A young man put on his aunt's raccoon coat and hat and a " +
                "mask, took a bat with a railroad spike through it, and leapt out at cars. It sold a great many " +
                "papers. Visitors came from as far as Dover, and some of them threw him chickens.",
            "He stopped when people began to turn up drunk and shooting, and owned up in 1987. The screams were " +
                "older than he was, and people went on reporting the monster after he'd hung up the coat.",
        ),
    ),
    "enfield-monster" to CreatureLore(
        listOf(
            "At about ten at night on April 25, 1973, a man in Enfield, Illinois heard scratching at his front door. " +
                "He opened it and saw something with \"three legs on it, a short body, two little short arms, and " +
                "two pink eyes as big as flashlights\". He fired four shots. It hissed like a wildcat and was gone in three jumps.",
            "The police found prints like a dog's, with six toe pads. People said it was an escaped kangaroo. The " +
                "man had kept a pet kangaroo in Australia, and said it wasn't one. In May he saw it again, on the " +
                "railroad trestle, in no hurry. A radio crew came to look, and said they had recorded its cries.",
            "Five young men were arrested for hunting it. Then sociologists came to study the town, and found no " +
                "more than three people who said they had seen anything. A boy who'd said it stepped on his feet " +
                "told them he had made that up. They thought the man might well have seen some real animal. They didn't say which.",
        ),
    ),
    "sinkhole-sam" to CreatureLore(
        listOf(
            "Marshes and shallow lakes once covered the country around Inman, Kansas. When they were drained, a few " +
                "sinkhole ponds were left. In the summer of 1952 people began to talk of something in one of them: a " +
                "wormy thing, fifteen to thirty feet long and as big around as a tire. Cars parked all round it, windows rolled up.",
            "That November a columnist from the Salina paper brought in an expert he had made up. The expert ruled " +
                "that it was a foopengerkle. It lived in caverns under Kansas, ate only plants, was terribly dumb, " +
                "and was also extinct, which it didn't seem to have noticed.",
            "The next year a reporter found people who said they'd seen it. They told of a fluted tail, a long fin " +
                "on its back and a grin that wasn't like a snake's. A farm boy had shot at it twice, and it hadn't " +
                "minded. She called it Kansas's answer to the Loch Ness Monster.",
        ),
    ),
    "lake-mazaska-serpent" to CreatureLore(
        listOf(
            "In August 1875 a Faribault paper announced that Shieldsville, Minnesota had \"a sensation in the shape " +
                "of an aquatic monster\". A mill owner and his wife had seen something reddish-brown go through the " +
                "lake like a log, only alive. People had been missing ducks and geese. Now they thought they knew why.",
            "In August 1886 a party of anglers watched it for nearly twenty minutes, thirty feet long and " +
                "glistening. Two weeks later a St. Paul paper gave it horns, a \"royal flush of teeth\", and scales " +
                "that went from yellow to blue to green. It had stood up, tossed its tail over its shoulder and walked out into the road.",
            "That witness was probably made up. He's supposed to have said that you never see it until after you've " +
                "been to Shieldsville. By 1893 it was breathing fire. In the 1970s the town held a winter Monster " +
                "Vigil, and raised a homemade monster through a hole in the ice.",
        ),
    ),
    "momo" to CreatureLore(
        listOf(
            "In July 1972 three children in Louisiana, Missouri, saw something at the edge of the woods. It was as " +
                "tall as a doorway and covered in black hair, with no neck and no face they could see. The papers " +
                "called it the Missouri Monster, or Mo Mo for short.",
            "The town searched Marzolf Hill, twenty and more at a time. They found a terrible smell, some " +
                "three-toed prints, and no monster. One paper gave it a low roar that rose to a shrill whistle. " +
                "The year before, two picnickers on Highway 79 had already lost a sack lunch to it.",
            "Some people saw colored lights over the hill, and a UFO investigator camped in the family's " +
                "backyard. The police thought it was a black bear. A Missouri writer has since said that much of it " +
                "was made up to keep the story going. From 1973 the amusement park near St. Louis had a Mo Mo ride.",
        ),
    ),
    "devil-monkey" to CreatureLore(
        listOf(
            "Before dawn one day in 1959 a couple were driving to Saltville, Virginia, when something ran at the " +
                "car. It had light, taffy-colored hair, a white blaze down its neck and belly, and two strong hind " +
                "legs. It kept up long enough to look in at the window.",
            "It left three long scratches in the metal, from the front door back. The driver stopped and got out " +
                "with a handgun, and was talked out of it. Around the same time, something is said to have torn the " +
                "top off a convertible with two nurses in it.",
            "Another family near Saltville saw a gray one on all fours, with a long muzzle and feet like a " +
                "kangaroo's. They thought it looked old. The couple's story wasn't printed until 2000, and nobody at " +
                "the time had called it a Devil Monkey.",
        ),
    ),
    "lake-kampeska-monster" to CreatureLore(
        listOf(
            "In 1886 men building a steamer on Lake Kampeska, at Watertown, South Dakota, reported a creature like a " +
                "snake, 20 feet long. Nobody took them seriously until four of the town's businessmen saw it too.",
            "In 1888 it broke up a picnic. This time it was 200 feet long and scaly, with a fluked tail and a " +
                "crested head as big as a yearling calf. It opened its jaws and gave \"the most unearthly laugh that " +
                "ever broke on mortal ears\". The party left their lunch and went home.",
            "The businessmen had allowed that it might be a very large sturgeon. Later papers wondered if it was " +
                "something they'd made up to bring in visitors. No sturgeon is known to laugh.",
        ),
    ),
    "el-reno-chicken-man" to CreatureLore(
        listOf(
            "One morning in December 1970 a farmer near El Reno, Oklahoma, found the door torn off his chicken coop " +
                "and several hens gone. There were strange handprints on the door and on the walls inside.",
            "The door went to the director of the Oklahoma City Zoo. The print was about seven inches by five, with " +
                "a crooked thumb. He said it was a primate's, that it went on all fours, and that it was barefoot. " +
                "In December.",
            "Nobody ever saw it. A reporter wrote that it liked chickens, and for want of a better name called it " +
                "the Abominable Chicken Man. In Calumet, 16 miles away, a man had been putting out bananas for a " +
                "chimpanzee since 1967. He never caught that either.",
        ),
    ),
    "derry-fairy" to CreatureLore(
        listOf(
            "On December 15, 1956 a man went into the woods of Derry, New Hampshire, to cut Christmas trees. " +
                "Something was standing there watching him. It was two feet tall and green, with wrinkled skin, a " +
                "big domed head, long floppy ears and nothing on.",
            "It had two slits for a nose, a clear film over its eyes, and stumps where its hands and feet should " +
                "have been. They looked at each other for about twenty minutes. Then he tried to catch it. It " +
                "screamed so horribly that he ran, and it was never seen again.",
            "He told nobody for six years. Then he wrote to an astronomer in Boston who looked into flying saucers. " +
                "The local paper doesn't seem to have heard about it at the time. As far as anyone can tell, he " +
                "never called it a fairy. That came later, and it does rhyme.",
        ),
    ),
    "devils-lake-monster" to CreatureLore(
        listOf(
            "In October 1894 a New York paper told the world about the sea serpent in Devils Lake, North Dakota: " +
                "alligator jaws, glaring red eyes, slimy green, with ragged fins on its sides. It came in August, " +
                "about sunset, and went slowly round the lake half a mile out.",
            "The next summer a fisherman was said to have hooked it, and been towed round the lake at high speed. In " +
                "1904 it had a darting tongue and eyes as big as goose eggs. In 1915 it lay on the water off the " +
                "summer resort while the crowds admired it, and by one account it was sixty feet long.",
            "The railroad had reached the lake in 1883, and a monster did the hotels no harm. One local paper said " +
                "the lake \"wouldn't be of much account\" without it. To the Dakota the lake is Mni Wakan, sacred " +
                "water. Their own story of it is a different one, and the newspapers never asked.",
        ),
    ),
    "boojum" to CreatureLore(
        listOf(
            "A grand hotel opened on Eaglenest Mountain, above Waynesville, North Carolina, around 1900. Its guests " +
                "were told about the neighbor: eight feet of shaggy gray hair with a human face. Some complained " +
                "that they'd heard it grunting with pleasure in the night, burying its treasure.",
            "The treasure was rubies, emeralds, amethysts and sapphires. The Boojum kept them in liquor jugs that " +
                "the tourists had thrown away, topped up with moonshine. Anyone who found a jug would drink it dry " +
                "and fall asleep, and the Boojum would come and take its stones back.",
            "A local girl called Annie looked into its sad eyes, and left home to live with it. When they lost each " +
                "other in the hills they would call, half owl and half monkey, until they met. The hotel burned in " +
                "1918. Its owner may have made the whole thing up for the cocktail hour.",
        ),
    ),
    "chatawa-monster" to CreatureLore(
        listOf(
            "The story goes that a circus train bound for New Orleans on the Illinois Central left the rails in the " +
                "Tangipahoa swamps, near Chatawa, Mississippi. In a car of its own, behind iron bars, was a " +
                "ferocious ape. When they looked, the cage was empty.",
            "A couple of weeks later it was seen near a convent school in the woods. A search party went out and " +
                "came back with nothing. Years afterwards a highway patrolman, plowing at night, caught something " +
                "upright and hairy in the tractor's headlights. He never went back to that field alone.",
            "Nobody has found any record of the wreck. The older boarders told the story to the new ones, so they " +
                "wouldn't run off home, and one remembered signs in the woods: \"Beware of the Chatawa monster\". " +
                "The nuns did see monkeys. A man down the road kept exotic animals, and some had got out.",
        ),
    ),
    "loveland-frog" to CreatureLore(
        listOf(
            "The 1972 reports came from two Loveland police officers, Ray Shockey and Mark Matthews, " +
                "a couple of weeks apart in March, both along Riverside Drive by the Little Miami.",
            "An older story, from 1955, tells of a businessman who saw three frog-like figures under " +
                "a bridge, one holding up something that gave off sparks. It's harder to trace, and may " +
                "have been told back into the legend later.",
            "In 2016 Matthews told a Cincinnati TV station that he had shot the creature he saw, and " +
                "that it was a large iguana with no tail, probably someone's escaped pet. Shockey, he " +
                "said, agreed it was what he'd seen.",
        ),
    ),
    "skunk-ape" to CreatureLore(
        listOf(
            "Dave Shealy grew up in Ochopee, on the edge of the Big Cypress, and says he first saw one " +
                "when he was ten. He runs the Skunk Ape Research Headquarters there now, with plaster " +
                "casts of its footprints, and on July 8, 2000 he filmed something shaggy crossing the swamp.",
            "That same year the Sarasota County Sheriff's Office got two photographs in the mail, with an " +
                "unsigned letter from a woman who said the animal in them had been taking apples off her " +
                "back porch. She thought it was an escaped orangutan. The Myakka photos are argued over still.",
            "The Florida Fish and Wildlife Conservation Commission has never confirmed it, and puts the " +
                "sightings down to bears, escaped primates and hoaxes. A writer for Smithsonian magazine " +
                "watched Shealy's video and saw a man in a gorilla suit.",
        ),
    ),
    "two-toed-tom" to CreatureLore(
        listOf(
            "Carl Carmer wrote the story down in Stars Fell on Alabama in 1934. In his telling, a farmer " +
                "called Pap Haines lost mule after mule to the gator, and every time the two-toed tracks " +
                "led back to its pond.",
            "As Esto tells it, Pap filled fifteen syrup buckets with dynamite and threw them in, and the " +
                "next thing he heard was Tom bellowing from the next pond over. Tom moved south over the " +
                "line to Sand Hammock Lake, where people said he roared back at the lumber mill's whistle.",
            "Esto has held a festival for him since 1987. Alligators do lose toes, to traps and to each " +
                "other, and a big bull can pass fourteen feet. A two-toed giant isn't impossible, only a " +
                "very long-lived one.",
        ),
    ),
    "pinky" to CreatureLore(
        listOf(
            "The five boaters of 1975 said its skin was almost pink, like boiled shrimp, and it was " +
                "Pinky from then on. Some accounts give it slanting eyes and a pair of horns like a " +
                "snail's.",
            "Stories of something in the river around Astor go back to 1953, and by the mid-1970s " +
                "fishermen up and down the St. Johns had their own. Some put it at thirty-five feet " +
                "long. In January 1976 the Tampa Tribune ran an artist's drawing of it.",
            "The Tribune also suggested manatees, which come into the St. Johns for its warm springs " +
                "and roll and play at the surface, longer than a man and very heavy. Arkansas's White " +
                "River has a monster explained the same way.",
        ),
    ),
    "giant-penguin" to CreatureLore(
        listOf(
            "The prints were about fourteen inches long and eleven wide, and over the next months they " +
                "turned up along two miles of beach. Then they appeared on the banks of the Suwannee " +
                "River, forty miles from the sea.",
            "Ivan Sanderson came down in October 1948 to study them, and decided only a giant penguin " +
                "could have made them. He said he saw it himself from a plane over the Suwannee that " +
                "autumn: greyish-yellow, about twelve feet long, with big flipper-like arms.",
            "In 1988 Tony Signorini told the St. Petersburg Times that he and his friend Al Williams " +
                "had made the tracks with a pair of cast-iron feet, inspired by a photo of dinosaur " +
                "footprints. He still had the feet. His obituary, in 2013, called him the Clearwater Monster.",
        ),
    ),
    "hopkinsville-goblin" to CreatureLore(
        listOf(
            "The Sutton family and their guests at the farmhouse near Kelly said the figures came up " +
                "to the windows and onto the roof for hours. The men fired at them with a shotgun and a " +
                "rifle, and the creatures floated down and came back.",
            "Late that night the family drove to the police station in Hopkinsville, and officers " +
                "came out to the house. They found bullet holes and no goblins, though nobody thought the" +
                " family was lying.",
            "Some investigators have suggested great horned owls, which are silvery in the moonlight," +
                " have glowing eyes and will defend their territory. Kelly holds a Little Green Men Days " +
                "festival every August.",
        ),
    ),
    "pukwudgie" to CreatureLore(
        listOf(
            "The name is Ojibwe. Henry Schoolcraft wrote down the Puck-wudj-ininee, \"the little wild " +
                "man of the woods that vanishes\", in 1839, and Longfellow put the Puk-Wudjies into " +
                "The Song of Hiawatha in 1855.",
            "On Cape Cod the story is told about Maushop, the Wampanoag giant. The little people grew " +
                "jealous of the love people had for him and turned to mischief, and Maushop drove them " +
                "off. Elizabeth Reynard wrote down that version in The Narrow Land in 1934.",
            "Today the stories gather in the Bridgewater Triangle, in Hockomock Swamp and the " +
                "Freetown-Fall River State Forest. On April 1, 2017, the Freetown police put up a " +
                "\"Pukwudgie Xing\" sign, and said mating season began and ended that same day.",
        ),
    ),
    "dover-demon" to CreatureLore(
        listOf(
            "On the night of April 21, 1977, seventeen-year-old Bill Bartlett was driving with two " +
                "friends along Farm Street in Dover when his headlights caught something creeping along a " +
                "stone wall. He drew it when he got home, and signed the drawing to swear he'd seen it.",
            "Around midnight John Baxter, fifteen, walking home on Miller Hill Road, met a small figure he " +
                "took at first for a friend. It ran down into a gully and stood by a tree, its long fingers " +
                "wrapped round the trunk. The next night Abby Brabham and Will Taintor passed something " +
                "like it by the bridge on Springdale Avenue. Abby remembered its eyes as green.",
            "The cryptozoologist Loren Coleman interviewed the witnesses and gave it its name. Skeptics " +
                "have suggested a moose calf or a prank, but none of the four ever said they'd made it up, " +
                "and nobody has reported it since.",
        ),
    ),
    "specter-moose" to CreatureLore(
        listOf(
            "The usual first report is a guide named Clarence Duffy's, at Lobster Lake in 1891, and a " +
                "Bangor lumberman, John Ross, is said to have seen it there a few months later. The accounts " +
                "disagree on the details, as campfire stories do.",
            "By November 1899 it had reached the New York papers, which made it pale, thirteen feet tall " +
                "and crowned with a rack ten feet across. Hunters who fired at it said the bullets went " +
                "through it, or that it was gone before they got there, and one sportsman is said to have " +
                "been chased off for trying.",
            "Pale moose are real: now and then one is born white or piebald. A rack ten feet wide " +
                "isn't. Al Michaud's book Hunting Old Moxie collects what's left of the story.",
        ),
    ),
    "northfield-pigman" to CreatureLore(
        listOf(
            "Northfield's story starts in 1971. Students out behind the high school during a dance came " +
                "running back in, saying something hairy had walked up on them like a man. Around then a " +
                "farmer heard an animal in his trash cans, put on the light, and saw it stand up.",
            "Drivers then began to meet it near the Devil's Washbowl, a hollow of streams and mossy rock " +
                "outside town. Teenagers who went looking said they found a cave with a bed of straw and " +
                "heaps of small bones, and heard a screech that seemed to circle them in the dark.",
            "Joseph Citro put it in print in 1999, in Green Mountains, Dark Tales, as a Northfield man had told " +
                "it to him, and says every version since comes from that one. Farm pigs do get loose, and will " +
                "go through anyone's trash. They don't do it standing up.",
        ),
    ),
    "goatman" to CreatureLore(
        listOf(
            "In Maryland the story was collected by a University of Maryland folklore student in May " +
                "1971, then written up that October by a reporter for the Prince George's County News, " +
                "who moved it to Fletchertown Road near Bowie.",
            "A dog was found dead near Fletchertown Road that year, and the neighbors blamed the " +
                "Goatman. The Washington Post covered it, and every back road in the county had its own " +
                "Goatman by the end of the year.",
            "In Kentucky the creature lives under the Pope Lick railroad trestle, and lures people up" +
                " onto the tracks. Ron Schildknecht's 1988 short film made it famous. Real people have " +
                "been killed by trains on the trestle, which is why it's fenced off.",
        ),
    ),
    "iliamna-lake-monster" to CreatureLore(
        listOf(
            "The pilot was Babe Alsworth, a bush pilot and fishing guide, and Bill Hammersley. In " +
                "September 1942 he and Hammersley crossed the lake low on the way to Iliamna village and " +
                "saw a group of huge fish below them.",
            "Alsworth told the story again to the cryptozoologist Loren Coleman in 1988, unchanged. " +
                "The fish, he said, were the color of dull aluminum, and ten feet long or more.",
            "White sturgeon are the usual explanation, though none has ever been caught in the lake. " +
                "Sleeper sharks and belugas have been suggested too.",
        ),
    ),
    "island-big-cat" to CreatureLore(
        listOf(
            "The Maui hunt began in June 2003. The state biologist Fern Duvall said six people had " +
                "had good looks at it, and thought it might be a leopard or a jaguar. Box traps were set " +
                "in lower Olinda.",
            "In July the state confirmed a big cat had killed a thirty-pound deer. In September a " +
                "Labrador was mauled in Olinda, and a vet said the wounds were a big cat's. Experts in " +
                "Arizona were flown in to set snares.",
            "The snares came out before Christmas 2003, and by March 2004 there had been no credible " +
                "sighting since. Whatever it was, a released exotic pet most likely, it was never caught.",
        ),
    ),
    "caiman" to CreatureLore(
        listOf(
            "Caimans aren't native to Hawaii, and keeping one there is illegal. Somebody had one " +
                "anyway, and in the early 1980s let it go in the Nuuanu valley above Honolulu.",
            "State Department of Agriculture crews baited a trap on a floating platform in the " +
                "reservoir and waited for months. The caiman was seen again and again, and never went " +
                "near it.",
            "Then the sightings stopped. An inspector was later sent to look at a body in the area " +
                "and found the caiman, dead, with its head gone. Nobody ever said who killed it.",
        ),
    ),
    "kraken" to CreatureLore(
        listOf(
            "Erik Pontoppidan, Bishop of Bergen, wrote in 1755 that the kraken was a mile and a half " +
                "round and could pull down a ship. A giant squid washed up in Newfoundland in the 1870s " +
                "and made the old tale a little less tall.",
            "Giant squid hunt in the dark half a mile down, and the first photograph of a live one " +
                "wasn't taken until 2004, off Japan.",
            "In 2020, Yannis Papastamatiou and his colleagues described an oceanic whitetip shark " +
                "photographed off Kona with rings of sucker scars down its side. The squid that made them" +
                " was at least as big as the shark.",
        ),
    ),
    "menehune" to CreatureLore(
        listOf(
            "The stories say the Menehune came to the islands before the Polynesian voyagers, and " +
                "kept to Kauai's valleys when the newcomers arrived. Some say they finally sailed away on" +
                " a floating island.",
            "A Menehune job had to be finished in one night or not at all. They were paid in shrimp " +
                "or fish, one apiece, and if dawn came or anyone watched, the work was left as it stood.",
            "The anthropologist Katharine Luomala studied the stories for the Bishop Museum. She " +
                "thought the name might come from manahune, a Tahitian word for commoners, the people who" +
                " did the heavy work.",
        ),
    ),
    "pacific-sea-serpent" to CreatureLore(
        listOf(
            "Hawaiian tradition has its own creatures of the water: the mo'o, great lizard spirits " +
                "that guard pools and fishponds, and the shark gods of the open sea.",
            "The most famous sighting of the century was made in 1848 by the officers of HMS " +
                "Daedalus, in the South Atlantic. Their report was printed in the Illustrated London " +
                "News, and after it every ship in every ocean that saw something odd wrote it up.",
            "In 1892 the Dutch zoologist A. C. Oudemans gathered nearly two hundred sea-serpent " +
                "reports into one book and decided they were all a giant long-necked seal. Oarfish, which" +
                " reach twenty-five feet and swim with their heads up, and rafts of floating kelp explain" +
                " many of them now.",
        ),
    ),
    "champ" to CreatureLore(
        listOf(
            "Samuel de Champlain is often said to have seen it in 1609, though what he described was " +
                "a big fish. The first reports of a serpent came in the nineteenth century, and in 1873 " +
                "P. T. Barnum offered \$50,000 for its hide.",
            "Sandra Mansi's photograph was taken in 1977 but not published until The New York Times " +
                "ran it in 1981. She couldn't say exactly where on the lake she had been, and she lost " +
                "the negative.",
            "In the early 1980s Vermont and New York both passed resolutions to protect Champ. " +
                "Skeptics point to lake sturgeon, otters, and floating logs bobbing up in the lake's " +
                "seiches.",
        ),
    ),
    "south-bay-bessie" to CreatureLore(
        listOf(
            "Reports of something long and dark in Lake Erie go back to the nineteenth century, and " +
                "the shallow western basin off Sandusky and Huron has always had the most.",
            "In 1993 the Huron Lagoons Marina drew the world's press by offering a reward, insured by" +
                " Lloyd's of London, of \$102,700 for Bessie, or any unknown animal at least thirty feet " +
                "long and a thousand pounds. A holding pen was even dug.",
            "Lake sturgeon, which can reach seven feet and live a century, are the usual explanation." +
                " The reward went unclaimed.",
        ),
    ),
    "bear-lake-monster" to CreatureLore(
        listOf(
            "Joseph C. Rich wrote to the Deseret News in July 1868 about a creature in the lake, seen" +
                " by settlers and known to the Shoshone, who said it carried off swimmers.",
            "Brigham Young sent a long rope so the settlers could try to haul it in. Rich himself is " +
                "said to have admitted, years later, that it was \"a whopper\".",
            "Sightings kept coming. In 2002 a local businessman said something swam alongside his " +
                "boat, and every summer a tour boat shaped like a monster takes visitors out on the lake.",
        ),
    ),
    "sea-serpent" to CreatureLore(
        listOf(
            "In August 1817 hundreds of people at Gloucester watched a serpent in the harbor over " +
                "many days. Boston's Linnaean Society took sworn statements from the witnesses and " +
                "printed them.",
            "The next year the Society described a little humped snake found in a field near the " +
                "harbor as the young of the great serpent and named it Scoliophis atlanticus. It was an " +
                "ordinary black snake with a deformed spine.",
            "Sightings went on along the New England coast for a hundred years. A line of porpoises, " +
                "a basking shark or a tangle of kelp explains many of them.",
        ),
    ),
    "altamaha-ha" to CreatureLore(
        listOf(
            "In 1830 Captain Delano of the schooner Eagle and others told a Darien newspaper about a sea " +
                "serpent in the sounds off the Georgia coast. Some say Delano had seen it in Doboy Sound " +
                "four years before.",
            "A timberman saw it on the river in the 1920s, and in 1980 it was reported stranded on a " +
                "sandbar near Catshead Creek, and again in Smith Lake. Most sightings come from the late " +
                "1960s on, and Darien's visitor centre has a sculpture of it.",
            "The usual suspects are sturgeon, alligator gar and manatees, all of which use the river. A " +
                "carcass that washed up on Wolf Island in 2018 turned out to be a hoax.",
        ),
    ),
    "white-river-monster" to CreatureLore(
        listOf(
            "On July 1, 1937, Bramlett Bateman reported something grey \"as wide as a car and three cars " +
                "long\" surfacing in an eddy near his land below Newport. Crowds came, a diver went down, " +
                "there was talk of a giant net, and it made Time magazine.",
            "It came back in 1971. On July 5 a sheriff found three-toed tracks fourteen inches long on " +
                "Towhead Island, and a path of flattened brush where something big had come ashore. One " +
                "witness said it sounded like a cross between a cow's moo and a horse's neigh.",
            "In 1973 the Arkansas legislature made a stretch of the river the White River Monster Refuge, " +
                "where it's against the law to harm it.",
        ),
    ),
    "carbuncle" to CreatureLore(
        listOf(
            "Carbuncle is an old name for a red gemstone. In older European lore a glowing carbuncle was " +
                "said to be set in the forehead of a serpent or a dragon.",
            "In Coventry the story is of a giant serpent in the wild country near the Connecticut line, with " +
                "a red stone in its forehead that lit up the woods. It has been told since at least the 1890s, " +
                "and in 1931 John Williams Haley wrote it up as The Legend of Carbuncle Pond.",
            "Carbuncle Pond is a kettle pond in the Nicholas Farm Management Area. The Providence Journal once " +
                "suggested the story grew up to explain the garnets that turn up in Rhode Island's rocks.",
        ),
    ),
    "rougarou" to CreatureLore(
        listOf(
            "Loup-garou is French for werewolf. French and Acadian settlers brought the belief to " +
                "Louisiana, and in Louisiana French the name wore down to rougarou.",
            "In the older French belief, you became one by breaking Lent seven years running. Along the " +
                "bayous it was told mostly to children: stay in after dark, or the rougarou will get you.",
            "Louisiana had no wolves for it to copy, and some tellings make it a shapeshifter that can " +
                "take any form. Houma holds a Rougarou Fest every October.",
        ),
    ),
    "dogman" to CreatureLore(
        listOf(
            "The song was \"The Legend\", recorded by Steve Cook, a DJ at WTCM in Traverse City, for " +
                "April Fools' Day 1987. It told of a dog-headed man seen every tenth year in a year " +
                "ending in seven. Listeners called in with their own stories.",
            "In 1991 the reporter Linda Godfrey wrote up the sightings on Bray Road, near Elkhorn, " +
                "Wisconsin, for a local paper, and spent the next thirty years collecting reports from " +
                "across the Midwest.",
            "Wolves and coyotes do stand on their hind legs to look over cover, and a bear or a big " +
                "dog in headlights can look very strange. Steve Cook still plays the song every year.",
        ),
    ),
    "black-panther" to CreatureLore(
        listOf(
            "Black leopards and black jaguars are real: the color comes from a gene that makes them " +
                "melanistic. But no cougar, the only big cat native to North America, has ever been found" +
                " black.",
            "In 2018 the U.S. Fish and Wildlife Service took the eastern cougar off the endangered " +
                "list, because it had been extinct since the 1930s. Western cougars are spreading east " +
                "again.",
            "A big black dog, a dark housecat close up, or a fisher can each look the part. Wildlife " +
                "agencies get dozens of reports a year, and none has ever produced a body.",
        ),
    ),
    "hoop-snake" to CreatureLore(
        listOf(
            "The hoop snake is one of the oldest American tall tales. It turns up in a letter from as" +
                " early as 1784, and later in the stories of Paul Bunyan and Pecos Bill.",
            "The folklorist Vance Randolph collected Ozark tellings in which a hoe handle the snake " +
                "struck swelled up so big it was sawn into boards to build a barn, and later shrank and " +
                "brought the barn down.",
            "The mud snake of the South is sometimes called the hoop snake, though it doesn't roll. " +
                "Snakes do now and then grab their own tails by mistake, and one or two seen that way may" +
                " be all it took.",
        ),
    ),
    "hidebehind" to CreatureLore(
        listOf(
            "In 1910 the forester William T. Cox wrote that the hidebehind preyed on lumberjacks, " +
                "dragged them back to its lair and ate only their insides. It could make itself so " +
                "thin that no trunk was too narrow to conceal it.",
            "It explained, in the bunkhouse, why a man who went off alone sometimes never came back. " +
                "The woods were big, and men did go missing.",
            "Cox wrote his book of such creatures for the amusement of other woodsmen, with " +
                "drawings by Coert Du Bois. The hidebehind is the one creature in it with no picture.",
        ),
    ),
    "tommyknocker" to CreatureLore(
        listOf(
            "The Cornish believed the knockers were the spirits of miners killed underground, or of " +
                "the Jews they said once worked the Cornish tin. Their knocking led you to a rich vein, " +
                "or warned you off a bad one.",
            "In the West, Cornish \"Cousin Jacks\" carried them into the hard-rock mines of Colorado," +
                " Nevada and California, and miners who weren't Cornish took them up too.",
            "Miners left part of their pasties for them. The knocking was most likely the rock " +
                "itself, creaking and shifting before a fall, which is a good reason to listen.",
        ),
    ),
    "barking-spider" to CreatureLore(
        listOf(
            "Australia does have spiders that make a noise: the whistling spiders, big tarantulas " +
                "that rub bristles on their jaws together to make a hiss you can hear across a room.",
            "America's barking spider is another kind of creature altogether. It has been blamed, " +
                "mostly by fathers and mostly at picnic tables, for any number of short, rude noises with" +
                " no other explanation.",
            "No barking spider has ever been caught. The usual advice is that if you hear one, it's " +
                "best not to ask who brought it.",
        ),
    ),
    "black-bear" to CreatureLore(
        listOf(
            "Black bears live in at least forty states, and they're the commonest large animal in " +
                "most of the places Bigfoot is reported.",
            "A bear walking upright, or one with mange that has lost most of its fur, looks " +
                "startlingly like a man. A bear's hind print, overlapped by its front print, can look " +
                "like one huge foot.",
            "Wildlife officers say most Bigfoot photos that can be identified show a bear, and the " +
                "rest are too blurred to show anything.",
        ),
    ),
    "mangy-coyote" to CreatureLore(
        listOf(
            "Sarcoptic mange is caused by a tiny mite that burrows into the skin. A badly infested " +
                "coyote loses its fur, its skin thickens and darkens, and it starves, which makes it " +
                "bolder round farms.",
            "The Texas \"chupacabras\" of the 2000s were brought in by ranchers who had shot or found" +
                " them, and DNA tests on them came back coyote, dog or a mix of the two.",
            "Benjamin Radford traced how a Puerto Rican vampire with spines became a hairless dog in " +
                "Texas, and the mange mite turned out to be at the centre of it.",
        ),
    ),
    "sandhill-crane" to CreatureLore(
        listOf(
            "Sandhill cranes stand four feet tall and have one of the longest fossil records of any " +
                "living bird. Their bugling call can be heard over two miles.",
            "Robert L. Smith of West Virginia University said in 1966 that a sandhill crane, off its " +
                "usual flyway, would account for the Mothman: the size, the wings, and the red round its " +
                "eyes.",
            "Witnesses said it was far bigger than any crane. But a big grey bird rising out of the " +
                "dark at a car's headlights is a hard thing to judge.",
        ),
    ),
    "river-otters" to CreatureLore(
        listOf(
            "North American river otters are four feet long nose to tail. Families travel together, " +
                "the mother first and the young following, and often swim in a line.",
            "A line of three or four otters seen from shore looks remarkably like one long animal " +
                "with humps, undulating as it goes. Several lake monster sightings have turned out to be " +
                "just that, once someone got closer.",
            "Otters were trapped out of many lakes and are now coming back to them, so the sightings " +
                "may be coming back too.",
        ),
    ),
)
