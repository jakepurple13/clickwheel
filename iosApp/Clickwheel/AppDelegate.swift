import Shared
import UIKit

@main
class AppDelegate: UIResponder, UIApplicationDelegate {
  func application(
    _ application: UIApplication,
    configurationForConnecting session: UISceneSession,
    options: UIScene.ConnectionOptions
  ) -> UISceneConfiguration {
    let configuration = UISceneConfiguration(name: nil, sessionRole: session.role)
    configuration.delegateClass = SceneDelegate.self
    return configuration
  }
}

class SceneDelegate: UIResponder, UIWindowSceneDelegate {
  var window: UIWindow?

  func scene(_ scene: UIScene, willConnectTo session: UISceneSession, options: UIScene.ConnectionOptions) {
    guard let scene = scene as? UIWindowScene else { return }
    let window = UIWindow(windowScene: scene)
    window.rootViewController = PlayerController()
    window.makeKeyAndVisible()
    self.window = window
  }
}

/// Holds the shared screen, and hides or colors the status bar the way it asks.
class PlayerController: UIViewController {
  private var barsHidden = true
  private var darkBody = false

  override var prefersStatusBarHidden: Bool { barsHidden }
  override var prefersHomeIndicatorAutoHidden: Bool { barsHidden }
  override var preferredStatusBarStyle: UIStatusBarStyle { darkBody ? .lightContent : .darkContent }
  override var preferredScreenEdgesDeferringSystemGestures: UIRectEdge { barsHidden ? .bottom : [] }

  override func viewDidLoad() {
    super.viewDidLoad()
    view.backgroundColor = .black
    let content = AppleDeviceKt.MainViewController { [weak self] hidden, dark in
      guard let self else { return }
      barsHidden = hidden.boolValue
      darkBody = dark.boolValue
      setNeedsStatusBarAppearanceUpdate()
      setNeedsUpdateOfHomeIndicatorAutoHidden()
      setNeedsUpdateOfScreenEdgesDeferringSystemGestures()
    }
    addChild(content)
    content.view.frame = view.bounds
    content.view.autoresizingMask = [.flexibleWidth, .flexibleHeight]
    view.addSubview(content.view)
    content.didMove(toParent: self)
  }
}
