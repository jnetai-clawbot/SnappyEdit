Snappy Edit
Android Image Editor

Project Location /home/jay/Documents/Scripts/AI/Opencode/Projects/ANDROID-APPS/Image-Editor/

Combine the great power of both snapseed (app for android for image editing) and Samsungs built in image edit tool that has the ability to add stickers (built in and custom uploaded stickers).

capable of editing images and videos to cover a certain spot on the screen with a timeline so it can appeer for the correct lengh of time at correct place and duration on the time line, allow resizing of stickers, and allow removal of stickers, or moving of stickers on the screen. (so make it more powerful than both apps referenced above.

Allow creating of moving gif images & videos from standard images (standard being jpg and moving being gif or apng or mp4).

allow recoloring or objects and an areas of images and video clips aswell as good effects and transitions for both images and videos.

Add ability to add emojis to pics and videos.
Allow text to be added to images and videos (allow multiple text objects that can be edited or style and color changed aswell as style of it like snapseed), allow opacity settings and effects. 

Allow changing speed of videos aswel as other video editing functions and features.

Example of a text sticker I want to be able to add (must look exactly like this and changeable resizable color picker must have all colours) /home/jay/Documents/Scripts/AI/Opencode/Projects/ANDROID-APPS/Image-Editor/example.jpeg

all the settings and options should retain from a saved profile and use previously used from last time if not profile saved on the app.

Use github workflows to build the app (and any update to it) and put finally release and any update for the app and place in  apk folder in the project location aswell as backup known working versions in Backup folder before doing major updates

Dont edit this prompt file

Never change anything in Backup folders (if it exists unlessyou backing up a current working version before making a major update or upgrade) but you can use them as a read-only reference if a mistake is made and you need to fix something or restore previously working versions

Save changes to file(s) in question

Then after files are added / edited then save any changes made to changes.txt

Implement persistent error handling and debugging throughout the project. Every failure, exception, or unexpected state should generate a clear error code, detailed debug output, and useful diagnostic information to help identify the exact cause quickly.

Do not remove debugging systems after issues are fixed — keep all error codes, logging, stack traces, validation checks, and diagnostic tools permanently integrated so that any future bugs, crashes, or unexpected behaviour can be traced and resolved efficiently.

Always use same key-store for each app made via github workflows so it can update correctly without requiring uninstallation

Save changes to changes.txt (create if not exists)

Tell me when ready to test (stay quiet after acknowledging you got the message / request / mission every time and stay quiet till its ready to test and respond only if fully complete  or if you need input from me or if I ask for an update)!

When giving final github release link (where applicable), make sure it points to the newest release but without the tag or filename so I can see the correct location without direct downloading the file as thats best practice!

Each app needs an About section showing
In about section it should say Made by jnetai.com
The full version number (same as github release version tag) also add a Check for update button (so internet permissions required) to check latest release version (tag in full)
Add a Share App button so users can share the app.
 
Each update should use same key store so the app can update and not require uninstall of the app to update it.

Each app should have its own local folder and own github repository and own keystore that remains the same so it can update without uninstall 1st and be dark centered themed and allow space at bottom so buttons or elements at the bottom of the app should not be cut off, it should look professional.

App compatibility: apps needs to work on samsung s8 and onwards and google pixel 6 and onwards
full path to Downloads is /storage/emulated/0/Download/ (called Downloads as an alias in android)

In releases on github a meaningful name should be used for example Tetris.apk (no need for a debug version of any app or game for android just put the debug version as the main version!

Github api tokens / passwords etc can be found in /home/jay/Documents/Scripts/AI/openclaw/password-vault/

Prime Directive is always build on github never on the pi (do it remotely with github never locally)
If a check for update ever fails in the app it should fallover to just opening link to latest github repo for this app.

Build the releases via github actions / workflows (not locally ever on pi (remember your prime directive)) in there own repository (1 per app and auto incriment versions in case user wants to ever go back)

Start now with all in order no questions asked!

<usage>

read file-location-path.ext
