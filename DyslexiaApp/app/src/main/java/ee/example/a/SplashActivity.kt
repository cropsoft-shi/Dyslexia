package ee.example.a

import android.content.Intent
import android.os.Bundle
import android.widget.Button
import androidx.appcompat.app.AppCompatActivity

class SplashActivity : AppCompatActivity() {

    private lateinit var loginButton: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_splash)

        // 初始化按钮
        loginButton = findViewById(R.id.btn_login)

        // 设置按钮点击事件
        loginButton.setOnClickListener {
            // 跳转到界面
            val intent = Intent(this, MainActivity::class.java)
            startActivity(intent)
            finish() // 关闭当前活动
        }
    }
}