package com.hpp.daftree.ui;

import static com.hpp.daftree.models.AppSession.isGuest;

import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.Toast;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;
import com.bumptech.glide.Glide;
import com.google.firebase.auth.AuthResult;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.hpp.daftree.DeleteAccountActivity;
import com.hpp.daftree.LoginActivity;
import com.hpp.daftree.ProfileViewModel;
import com.hpp.daftree.R;
import com.hpp.daftree.database.AppDatabase;
import com.hpp.daftree.databinding.ActivityProfileBinding;
import com.hpp.daftree.database.User;
import com.hpp.daftree.models.DaftreeRepository;
import com.hpp.daftree.syncmanagers.FirestoreSyncManager;
import com.hpp.daftree.syncmanagers.SyncPreferences;
import com.hpp.daftree.utils.GoogleAuthHelper;
import com.hpp.daftree.utils.LicenseManager;
import com.hpp.daftree.utils.SecureLicenseManager;
import com.hpp.daftree.utils.VersionManager;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;

public class ProfileActivity extends BaseActivity {

    private ActivityProfileBinding binding;
    private ProfileViewModel viewModel;
    private User currentUserProfile;
    private FirebaseUser firebaseUser;
    private Uri selectedImageUri;

    private SyncPreferences sharedPrefsManager;
private  DaftreeRepository repository;
private  GoogleAuthHelper googleAuthHelper;
    private final ActivityResultLauncher<Intent> imagePickerLauncher = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(),
            result -> {
                if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                    selectedImageUri = result.getData().getData();
                    Glide.with(this)
                            .load(selectedImageUri)
                            .into(binding.profileImageView);
                }
            }
    );

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityProfileBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        viewModel = new ViewModelProvider(this).get(ProfileViewModel.class);


        sharedPrefsManager = new SyncPreferences(this);
        repository = new DaftreeRepository(getApplication());
       if(!isGuest()) {
           googleAuthHelper = new GoogleAuthHelper(this, new LicenseManager(this), repository);
           firebaseUser = FirebaseAuth.getInstance().getCurrentUser();
           if (firebaseUser == null) {
               Toast.makeText(this, "المستخدم غير مسجل", Toast.LENGTH_SHORT).show();
               finish();
               return;
           }
       }else{
           binding.deleteProfileButton.setVisibility(View.GONE);
       }
        setupToolbar();
        observeUserProfile();
        binding.profileImageLayout.setOnClickListener(v -> openGallery());
        binding.saveProfileButton.setOnClickListener(v -> saveUserProfile());
        binding.deleteProfileButton.setOnClickListener(v -> deleteAccount());
    }
    private  void deleteAccount(){
        // هنا يتم فتح صفحة الحذف
        startActivity(new Intent(this, DeleteAccountActivity.class));
finish();
       // startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("https://hpp-daftree.web.app/delete-account.html")));

    }
    private void performLogout() {
// وهذه دوال حذف البيانات محليا وتسجيل الخروج من الحساب
        // إيقاف المزامنة
        FirestoreSyncManager.getInstance().stopListening();
        // تسجيل الخروج من Firebase
        FirebaseAuth.getInstance().signOut();
        new VersionManager(this).setFirestoreUser_isAdded(false);
        // مسح البيانات المحلية
        SharedPreferences prefs = getSharedPreferences("prefs_uid", MODE_PRIVATE);
        prefs.edit().clear().apply();
        sharedPrefsManager.setFirstSyncComplete(false);
        googleLogoutForcs();
        // حذف قاعدة البيانات المحلية
        AppDatabase.databaseWriteExecutor.execute(() -> {
            AppDatabase db = AppDatabase.getDatabase(this);
            db.close();

            File databaseFile = getDatabasePath("daftree_database");
            if (databaseFile.exists()) databaseFile.delete();

            File databaseWal = getDatabasePath("daftree_database-wal");
            if (databaseWal.exists()) databaseWal.delete();

            File databaseShm = getDatabasePath("daftree_database-shm");
            if (databaseShm.exists()) databaseShm.delete();
        });

        // التوجيه إلى شاشة تسجيل الدخول
        Intent intent = new Intent(this, LoginActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }
    private void googleLogoutForcs() {
        googleAuthHelper.signOut(new GoogleAuthHelper.AuthCallback() {
            @Override
            public void onSignInProgress(String message) {
            }

            @Override
            public void onSignInSuccess(FirebaseUser user, AuthResult authResult) {
            }

            @Override
            public void onSignInFailure(String error) { /* Not used */ }

            @Override
            public void onSignOutSuccess() {
                // سيتم استدعاء onSignedOut() تلقائيًا من المستمع
//            performLogout();
            }
        });
    }

    private void setupToolbar() {
        binding.toolbarProfile.setNavigationOnClickListener(v -> finish());
    }

    private void openGallery() {
        Intent intent = new Intent(Intent.ACTION_PICK);
        intent.setType("image/*");
        imagePickerLauncher.launch(intent);
    }

    private void observeUserProfile() {
        showLoading(true);
        viewModel.getUserProfile().observe(this, user -> {
            showLoading(false);
            if (user != null) {
                currentUserProfile = user;
                binding.profileNameEdittext.setText(user.getName());
                binding.profileCompanyEdittext.setText(user.getCompany());
                binding.profileAddressEdittext.setText(user.getAddress());
                binding.profilePhoneEdittext.setText(user.getPhone());
                binding.profileEmailEdittext.setText(user.getEmail());

                // **تم إصلاح منطق عرض الصورة المحفوظة هنا**
                String imagePath = user.getProfileImageUri();
                if (imagePath != null && !imagePath.isEmpty()) {
                    Glide.with(this)
                            .load(new File(imagePath)) // **<-- هذا هو السطر الذي تم إصلاحه**
                            .placeholder(R.drawable.ic_person) // استخدم أيقونة شخص كصورة مؤقتة
                            .into(binding.profileImageView);
                }
            } else {
                // إذا لم يكن هناك ملف شخصي محلي، استخدم بيانات Firebase Auth
                currentUserProfile = new User(); // إنشاء كائن جديد
                binding.profileNameEdittext.setText(firebaseUser.getDisplayName());
                binding.profileEmailEdittext.setText(firebaseUser.getEmail());
            }
        });
    }

    private void saveUserProfile() {
        String name = binding.profileNameEdittext.getText().toString().trim();
        String company = binding.profileCompanyEdittext.getText().toString().trim();
        String address = binding.profileAddressEdittext.getText().toString().trim();
        String phone = binding.profilePhoneEdittext.getText().toString().trim();
        String email = binding.profileEmailEdittext.getText().toString().trim();
        if (name.isEmpty()) {
            binding.profileNameEdittext.setError("الاسم مطلوب");
            return;
        }

        if (currentUserProfile == null) {
            currentUserProfile = new User();
        }
        String users, uid;
        if (isGuest()) {
            users = "guests";
            uid = SecureLicenseManager.getInstance(this).guestUID();
        } else {
            users = "users";
            uid = FirebaseAuth.getInstance().getCurrentUser().getUid();
        }
        currentUserProfile.setName(name);
        currentUserProfile.setCompany(company);
        currentUserProfile.setAddress(address);
        currentUserProfile.setPhone(phone);
        currentUserProfile.setEmail(email);
        currentUserProfile.setOwnerUID(uid);

        // حفظ مسار الصورة إذا تم اختيار صورة جديدة
        if (selectedImageUri != null) {
            String imagePath = saveImageToInternalStorage(selectedImageUri);
            if (imagePath != null) {
                currentUserProfile.setProfileImageUri(imagePath); // حفظ المسار الداخلي
            }
        }

        viewModel.updateUserProfile(currentUserProfile);

        Toast.makeText(this, "تم حفظ البيانات بنجاح", Toast.LENGTH_SHORT).show();
        finish();
    }

    private void showLoading(boolean isLoading) {
        binding.profileProgressBar.setVisibility(isLoading ? View.VISIBLE : View.GONE);
        binding.saveProfileButton.setVisibility(isLoading ? View.GONE : View.VISIBLE);
    }

    private String saveImageToInternalStorage(Uri uri) {
        try (InputStream inputStream = getContentResolver().openInputStream(uri)) {
            File file = new File(getFilesDir(), "profile_image.jpg");
            try (FileOutputStream outputStream = new FileOutputStream(file)) {
                byte[] buffer = new byte[1024];
                int read;
                while ((read = inputStream.read(buffer)) != -1) {
                    outputStream.write(buffer, 0, read);
                }
            }
            return file.getAbsolutePath(); // سنحفظ هذا المسار المطلق
        } catch (IOException e) {
            e.printStackTrace();
            return null;
        }
    }
}