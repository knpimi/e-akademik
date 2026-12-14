import { useSession } from "@/features/user/use-session";
import { getUserIdFromJwt } from "@/features/user/jwt";
import ProfileScreen from "./profile-screen";

export default function ProfileScreenWrapper() {
  const { token } = useSession();
  const userId = getUserIdFromJwt(token);

  if (userId === null) {
    return null;
  }

  return <ProfileScreen userId={userId} />;
}
