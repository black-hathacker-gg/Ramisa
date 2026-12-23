package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.core.navigation.Screen

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SafetyToolDetailsSheet(
  route: Screen,
  title: String,
  description: String,
  icon: ImageVector,
  isBangla: Boolean,
  onDismiss: () -> Unit,
  onOpen: () -> Unit
) {
  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp)
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
        .padding(start = 20.dp, end = 20.dp, bottom = 24.dp)
        .testTag("tool_details_sheet"),
      verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
      ) {
        Icon(
          icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(24.dp)
        )
        Text(title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
      }
      Text(description, style = MaterialTheme.typography.bodyLarge)
      toolDetails[route]?.let { (english, bangla) ->
        Surface(
          color = MaterialTheme.colorScheme.secondaryContainer,
          shape = RoundedCornerShape(16.dp),
          modifier = Modifier.fillMaxWidth()
        ) {
          Text(
            if (isBangla) bangla else english,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.padding(14.dp)
          )
        }
      }
      Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
          Text(if (isBangla) "বন্ধ করুন" else "Close")
        }
        Button(onClick = onOpen, modifier = Modifier.heightIn(min = 48.dp).testTag("btn_open_tool_details")) {
          Text(if (isBangla) "টুল খুলুন" else "Open tool")
        }
      }
    }
  }
}

private val toolDetails = mapOf(
  Screen.SafeJourney to (
    "Enter your route, optional vehicle/rickshaw plate and expected time. Share details via Android share sheet and check in on arrival." to
      "রুট, গাড়ি বা রিকশার নম্বর ও সময় লিখুন। অ্যান্ড্রয়েড শেয়ার থেকে তথ্য পাঠান ও পৌঁছে চেক-ইন করুন।"
  ),
  Screen.FakeCall to (
    "Choose a caller and a delay. This simulates an incoming call on your phone and may ring or vibrate." to
      "কলার ও সময় বেছে নিন। এটি ফোনে আসা কলের মতো দেখায় এবং রিং বা কম্পন হতে পারে।"
  ),
  Screen.SafetyTimer to (
    "Set a deadline and keep the timer screen open. A missed check-in attempts to send SMS to eligible contacts when SMS access and cellular service are available." to
      "সময় ঠিক করে টাইমার স্ক্রিন খোলা রাখুন। চেক-ইন মিস হলে, অনুমতি ও মোবাইল সেবা থাকলে যোগ্য পরিচিতিদের SMS পাঠানোর চেষ্টা হবে।"
  ),
  Screen.EmergencyContacts to (
    "Check each number and choose SMS and call options. A saved contact is eligible for SOS SMS only if SMS is enabled and the number is usable." to
      "প্রতিটি নম্বর দেখে SMS ও কলের বিকল্প ঠিক করুন। সঠিক নম্বর ও SMS চালু থাকলে পরিচিতিকে SOS SMS পাঠানো যায়।"
  ),
  Screen.ThreatGuard to (
    "Allow microphone access to analyze sounds on the device. Detection can miss sounds or misclassify them. A confirmed prompt opens SOS review." to
      "ডিভাইসেই শব্দ বিশ্লেষণের জন্য মাইক্রোফোনের অনুমতি দিন। শনাক্তকরণ ভুল হতে পারে। নিশ্চিত করলে SOS পর্যালোচনা খুলবে।"
  ),
  Screen.SirenStrobe to (
    "Choose sound or flash deliberately. Either can draw attention nearby. You can stop playback from the same screen." to
      "পরিস্থিতি দেখে শব্দ বা আলো বেছে নিন। এতে আশপাশের মনোযোগ আকৃষ্ট হতে পারে। একই স্ক্রিন থেকে বন্ধ করতে পারবেন।"
  ),
  Screen.HardwareTrigger to (
    "Check which triggers your device supports. Review any automatic action before enabling the shortcut." to
      "আপনার ডিভাইসে কোন ট্রিগার চলে দেখুন। শর্টকাট চালুর আগে স্বয়ংক্রিয় কাজগুলো পরীক্ষা করুন।"
  ),
  Screen.LockScreenSos to (
    "Android notification access is needed for the lock-screen shortcut. Direct SMS has a separate opt-in and requires SMS permission." to
      "লকস্ক্রিন শর্টকাটে অ্যান্ড্রয়েড নোটিফিকেশনের অনুমতি দরকার। সরাসরি SMS আলাদা করে চালু করতে হয়।"
  ),
  Screen.StealthMode to (
    "Set and remember your safety PIN before using the calculator disguise. Android settings and notifications can still reveal the app." to
      "ক্যালকুলেটরের ছদ্মবেশ ব্যবহার করার আগে নিরাপত্তা PIN ঠিক করে মনে রাখুন। অ্যান্ড্রয়েড সেটিংস বা নোটিফিকেশনে অ্যাপ দেখা যেতে পারে।"
  ),
  Screen.MeshNetwork to (
    "This tool is a local simulation. Use it to see the relay workflow without contacting nearby devices or sending an SOS." to
      "এটি ডিভাইসের অনুশীলন। পাশের ডিভাইসে যোগাযোগ বা SOS না পাঠিয়েই রিলে পদ্ধতি দেখুন।"
  ),
  Screen.BatteryPing to (
    "Preview the alert before enabling it. Live SMS needs eligible contacts, SMS permission and cellular service. Location is included when available." to
      "চালুর আগে অ্যালার্টের নমুনা দেখুন। SMS-এর জন্য যোগ্য পরিচিতি, অনুমতি ও মোবাইল সেবা দরকার। অবস্থান পাওয়া গেলে তা যোগ হবে।"
  ),
  Screen.DangerMap to (
    "Street tiles come from OpenStreetMap. Hazard reports are time-limited, Safe Places lists emergency desks, and Offline Maps downloads regional tiles." to
      "রাস্তার মানচিত্র OpenStreetMap থেকে আসে। রিপোর্ট সময়সীমাবদ্ধ, নিরাপদ স্থানে জরুরি ডেস্ক রয়েছে এবং অফলাইন মানচিত্র সংরক্ষণ করা যায়।"
  ),
  Screen.CommunitySafety to (
    "Posting to the shared community needs a signed-in account and a connection. Reports can be unverified, so avoid including identifying details." to
      "কমিউনিটিতে পোস্ট করতে সাইন-ইন ও ইন্টারনেট দরকার। রিপোর্ট যাচাই নাও হতে পারে, তাই ব্যক্তিগত পরিচয় দেবেন না।"
  ),
  Screen.SafetyGuide to (
    "Reviewed emergency guidance, first aid steps, escape-focused defense concepts, and wellness helplines from named sources." to
      "বিশ্বস্ত উৎস থেকে নেওয়া নিরাপত্তা নির্দেশিকা, প্রাথমিক চিকিৎসা, আত্মরক্ষা ও সহায়তা নম্বর পড়ুন।"
  ),
  Screen.LegalAid to (
    "Prepare a draft and review it before sharing it with a qualified provider." to
      "খসড়া তৈরি করুন এবং উপযুক্ত সেবাদাতাকে দেওয়ার আগে পড়ে দেখুন।"
  ),
  Screen.CyberCrimeSupport to (
    "Analyze suspicious phishing, blackmail, impersonation, or cyberbullying signs in one workflow and export an evidence packet." to
      "ফিশিং, ব্ল্যাকমেইল, ফেক আইডি বা হয়রানি এক জায়গায় বিশ্লেষণ করুন ও প্রমাণ প্রস্তুত করুন।"
  ),
  Screen.History to (
    "Read each recipient’s outcome separately. A sent status records modem acceptance. A delivered status needs a carrier receipt." to
      "প্রতি প্রাপকের অবস্থা আলাদা দেখুন। ‘পাঠানো’ মানে ডিভাইস গ্রহণ করেছে। ‘পৌঁছেছে’ দেখাতে অপারেটরের রসিদ দরকার।"
  ),
  Screen.MedicalEmergencyMode to (
    "Keep your blood group, allergies, medications, conditions, and emergency contacts ready on-device for responders, even offline." to
      "রক্তের গ্রুপ, অ্যালার্জি, ওষুধ, স্বাস্থ্য অবস্থা ও জরুরি পরিচিতি ডিভাইসে সংরক্ষিত রাখুন — অফলাইনেও দেখা যাবে।"
  ),
  Screen.CrashDetection to (
    "Uses accelerometer and gyroscope on-device to detect impact-like motion. A countdown prompt always asks you to confirm before opening SOS." to
      "ডিভাইসের এক্সেলেরোমিটার ও জাইরোস্কোপ দিয়ে ধাক্কা শনাক্ত করে। SOS খোলার আগে সবসময় আপনার নিশ্চিতকরণ চায়।"
  ),
  Screen.DisasterAlerts to (
    "Filter fire, flood, cyclone, earthquake, and storm advisories by area or severity with offline bilingual checklists and emergency numbers." to
      "এলাকা বা গুরুত্ব অনুযায়ী আগুন, বন্যা, ঘূর্ণিঝড় ও ভূমিকম্পের সতর্কতা ও অফলাইন চেকলিস্ট দেখুন।"
  ),
  Screen.BreakdownAssistance to (
    "Build a shareable roadside assistance message with vehicle details and GPS coordinates alongside official highway and emergency hotlines." to
      "গাড়ির তথ্য ও GPS অবস্থানসহ শেয়ারযোগ্য সহায়তা বার্তা তৈরি করুন এবং সরকারি হাইওয়ে হটলাইন দেখুন।"
  ),
  Screen.MissingPerson to (
    "Create a structured missing-person alert and police General Diary (GD) draft with direct links to 999 and Child Helpline 1098." to
      "নিখোঁজ ব্যক্তির দ্রুত শেয়ারযোগ্য এলার্ট ও থানার জিডি খসড়া তৈরি করুন এবং ৯৯৯ ও ১০৯৮-এ যোগাযোগ করুন।"
  ),
  Screen.VoiceToReport to (
    "Speak or type an incident in Bangla, Banglish, or English to turn it into a structured draft report ready to copy or share." to
      "বাংলা, বাংলিশ বা ইংরেজিতে বলুন বা লিখুন — এটি গোছানো ঘটনার রিপোর্ট খসড়ায় রূপান্তরিত করবে।"
  ),
  Screen.MultimodalHazard to (
    "Pick a photo or add visual cues offline to generate a suggested hazard classification and send the draft to the safety map." to
      "ছবি বেছে নিন বা দৃশ্যমান তথ্য দিন — অফলাইনেই ঝুঁকির খসড়া তৈরি করে নিরাপত্তা মানচিত্রে পাঠান।"
  ),
  Screen.VerifiedAssistant to (
    "Ask emergency, first-aid, legal, or support questions answered strictly from reviewed, source-attributed guidance with zero guesswork." to
      "জরুরি, প্রাথমিক চিকিৎসা বা আইনি প্রশ্ন করুন — শুধু যাচাইকৃত ও সূত্রসহ তথ্য দেখানো হয়।"
  ),
  Screen.IncidentClassifier to (
    "Classifies incident notes into Medical, Physical, Environmental, Road, or Cyber domains with transparent keyword reasoning." to
      "ঘটনার বিবরণকে চিকিৎসা, শারীরিক, পরিবেশগত, সড়ক বা সাইবার বিভাগে স্বচ্ছভাবে শ্রেণিবদ্ধ করে।"
  ),
  Screen.EvidenceAnalyzer to (
    "Add transcribed audio, picked photo cues, or text notes, then organize them into a chronological, shareable evidence bundle." to
      "অডিও ট্রান্সক্রিপ্ট, ছবির তথ্য বা নোট যোগ করে সময়ানুক্রমিক ও শেয়ারযোগ্য প্রমাণ বান্ডেল তৈরি করুন।"
  ),
  Screen.OfflineEmergency to (
    "Access emergency dialers, saved trusted contacts, your medical card, bundled first-aid guides, and offline maps without internet." to
      "ইন্টারনেট ছাড়াই জরুরি নম্বর, সংরক্ষিত পরিচিতি, মেডিকেল কার্ড, প্রাথমিক চিকিৎসা ও অফলাইন মানচিত্র দেখুন।"
  ),
  Screen.PostIncident to (
    "Follow a recovery checklist and connect with verified medical, legal, psychological, and shelter support resources." to
      "ঘটনার পরের চেকলিস্ট অনুসরণ করুন এবং চিকিৎসা, আইনি, মানসিক ও আশ্রয় সহায়তায় যোগাযোগ করুন।"
  )
)
